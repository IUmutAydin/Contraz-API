package com.founder.fileservice.unit.service.club;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

import com.founder.fileservice.dto.request.club.ClubBannerUploadRequest;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.event.club.ClubBannerDeletedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.exception.error.club.ClubException;
import com.founder.fileservice.exception.error.file.FileException;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.service.club.ClubAccessService;
import com.founder.fileservice.service.club.ClubBannerService;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubBannerServiceTest {

    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    @Mock
    private FilePersistenceHelper persistenceHelper;

    @Mock
    private ClubAccessService clubAccessService;

    @Mock
    private S3Service s3Service;

    @Mock
    private FileValidator fileValidator;

    @Mock
    private S3Properties s3Properties;

    @Mock
    private S3Properties.Upload uploadProperties;

    @InjectMocks
    private ClubBannerService clubBannerService;

    @BeforeEach
    void setUp() {
        lenient().when(s3Properties.upload()).thenReturn(uploadProperties);
        lenient().when(uploadProperties.cacheControl()).thenReturn(CACHE_CONTROL);
    }

    @Test
    void requestUploadUrl_manager_createsPendingMetadataAndPresignedUrl() {
        var request = new ClubBannerUploadRequest("banner.png", "image/png", 4096L);
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/banner");
        when(fileValidator.preValidate("banner.png", "image/png", 4096L)).thenReturn("png");
        when(persistenceHelper.saveNewClubBannerMetadata(eq(7), eq(1), eq("banner.png"),
                anyString(), eq("image/png"), eq(4096L))).thenReturn(metadata);
        when(s3Service.generatePresignedUploadUrl(anyString(), eq("image/png"), eq(4096L)))
                .thenReturn("http://upload-url");

        var result = clubBannerService.requestUploadUrl(7, 1, request);

        assertThat(result.id()).isEqualTo(12);
        assertThat(result.uploadUrl()).isEqualTo("http://upload-url");
        assertThat(result.cacheControl()).isEqualTo(CACHE_CONTROL);
        var objectKeyCaptor = ArgumentCaptor.forClass(String.class);
        verify(persistenceHelper).saveNewClubBannerMetadata(eq(7), eq(1), eq("banner.png"),
                objectKeyCaptor.capture(), eq("image/png"), eq(4096L));
        assertThat(objectKeyCaptor.getValue()).isEqualTo("clubs/7/banner");
        verify(s3Service).generatePresignedUploadUrl("clubs/7/banner", "image/png", 4096L);
    }

    @Test
    void requestUploadUrl_nonManager_deniesBeforeCreatingMetadata() {
        var request = new ClubBannerUploadRequest("banner.png", "image/png", 4096L);
        doThrow(new ClubException(BusinessErrorCodes.CLUB_ACCESS_FORBIDDEN))
                .when(clubAccessService).requireManager(7, 2);

        assertThatThrownBy(() -> clubBannerService.requestUploadUrl(7, 2, request))
                .isInstanceOf(ClubException.class);

        verify(persistenceHelper, never()).saveNewClubBannerMetadata(
                anyInt(), anyInt(), anyString(), anyString(), anyString(), anyLong());
        verify(s3Service, never()).generatePresignedUploadUrl(anyString(), anyString(), anyLong());
    }

    @Test
    void confirm_pendingManager_completesAndPublishes() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/pending.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(HeadObjectResponse.builder().build());
        when(s3Service.generateDownloadUrl(eq(metadata.getObjectKey()), any(Instant.class)))
                .thenReturn("http://banner-url");
        when(persistenceHelper.confirmClubBannerAndPublish(eq(12), any(ClubBannerUploadedEvent.class), any(Instant.class)))
                .thenReturn(true);

        var result = clubBannerService.confirm(7, 12, 1);

        assertThat(result.bannerUrl()).isEqualTo("http://banner-url");
        var eventCaptor = ArgumentCaptor.forClass(ClubBannerUploadedEvent.class);
        verify(persistenceHelper).confirmClubBannerAndPublish(eq(12), eventCaptor.capture(), any(Instant.class));
        var event = eventCaptor.getValue();
        assertThat(event.clubId()).isEqualTo(7);
        assertThat(event.bannerUrl()).isEqualTo("http://banner-url");

    }

    @Test
    void confirm_completedBanner_returnsDownloadUrlWithoutRepeatingConfirmation() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/completed.png");
        metadata.setStatus(FileStatus.COMPLETED);
        metadata.setUpdatedAt(Instant.parse("2026-08-31T10:30:00Z"));
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.generateDownloadUrl(metadata.getObjectKey(), metadata.getUpdatedAt()))
                .thenReturn("http://banner-url");

        var result = clubBannerService.confirm(7, 12, 1);

        assertThat(result.bannerUrl()).isEqualTo("http://banner-url");
        verify(s3Service, never()).headObject(anyString());
        verify(persistenceHelper, never()).confirmClubBannerAndPublish(anyInt(), any(ClubBannerUploadedEvent.class),
                any(Instant.class));

    }

    @Test
    void confirm_wrongClubOrUploader_deniesBeforeS3Access() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/pending.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);

        assertThatThrownBy(() -> clubBannerService.confirm(8, 12, 1))
                .isInstanceOf(FileException.class);
        assertThatThrownBy(() -> clubBannerService.confirm(7, 12, 2))
                .isInstanceOf(FileException.class);

        verify(s3Service, never()).headObject(anyString());
    }

    @Test
    void confirm_missingS3Object_throwsBannerNotFound() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/missing.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey()))
                .thenThrow(NoSuchKeyException.builder().build());

        assertThatThrownBy(() -> clubBannerService.confirm(7, 12, 1))
                .isInstanceOf(FileException.class);
        verify(persistenceHelper, never()).confirmClubBannerAndPublish(anyInt(), any(ClubBannerUploadedEvent.class),
                any(Instant.class));
    }

    @Test
    void confirm_nonPendingBanner_throwsStateError() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/failed.png");
        metadata.setStatus(FileStatus.FAILED);
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);

        assertThatThrownBy(() -> clubBannerService.confirm(7, 12, 1))
                .isInstanceOf(FileException.class);
        verify(s3Service, never()).headObject(anyString());
    }

    @Test
    void confirm_concurrentConfirmation_returnsUrlWithoutPublishing() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/pending.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(HeadObjectResponse.builder().build());
        when(s3Service.generateDownloadUrl(eq(metadata.getObjectKey()), any(Instant.class)))
                .thenReturn("http://banner-url");
        when(persistenceHelper.confirmClubBannerAndPublish(eq(12), any(ClubBannerUploadedEvent.class), any(Instant.class)))
                .thenReturn(false);

        var result = clubBannerService.confirm(7, 12, 1);

        assertThat(result.bannerUrl()).isEqualTo("http://banner-url");

    }

    @Test
    void requestUploadUrl_usesStableClubBannerObjectKey() {
        var request = new ClubBannerUploadRequest("banner.png", "image/png", 4096L);
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/banner");
        when(fileValidator.preValidate("banner.png", "image/png", 4096L)).thenReturn("png");
        when(persistenceHelper.saveNewClubBannerMetadata(eq(7), eq(1), eq("banner.png"), anyString(),
                eq("image/png"), eq(4096L))).thenReturn(metadata);
        when(s3Service.generatePresignedUploadUrl(anyString(), eq("image/png"), eq(4096L)))
                .thenReturn("http://upload-url");

        clubBannerService.requestUploadUrl(7, 1, request);

        verify(persistenceHelper).saveNewClubBannerMetadata(7, 1, "banner.png", "clubs/7/banner",
                "image/png", 4096L);
        verify(s3Service).generatePresignedUploadUrl("clubs/7/banner", "image/png", 4096L);
    }

    @Test
    void deleteBanner_existingBanner_deletesObjectAndPublishesEvent() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/banner");
        metadata.setStatus(FileStatus.COMPLETED);
        when(persistenceHelper.findActiveClubBanner(7)).thenReturn(Optional.of(metadata));
        when(persistenceHelper.deleteClubBannerAndPublish(eq(12), any(ClubBannerDeletedEvent.class)))
                .thenReturn(true);

        clubBannerService.deleteBanner(7, 1);

        verify(s3Service).deleteFile(metadata.getObjectKey());
        var eventCaptor = ArgumentCaptor.forClass(ClubBannerDeletedEvent.class);
        verify(persistenceHelper).deleteClubBannerAndPublish(eq(12), eventCaptor.capture());
        assertThat(eventCaptor.getValue().clubId()).isEqualTo(7);
    }

    @Test
    void deleteBanner_withoutBanner_doesNothingAfterAccessCheck() {
        when(persistenceHelper.findActiveClubBanner(7)).thenReturn(Optional.empty());

        clubBannerService.deleteBanner(7, 1);

        verify(s3Service, never()).deleteFile(anyString());
    }

    @Test
    void deleteBanner_forModeration_deletesWithoutManagerCheck() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/banner");
        metadata.setStatus(FileStatus.COMPLETED);
        when(persistenceHelper.findActiveClubBanner(7)).thenReturn(Optional.of(metadata));
        when(persistenceHelper.deleteClubBannerAndPublish(eq(12), any(ClubBannerDeletedEvent.class)))
                .thenReturn(true);

        clubBannerService.deleteBanner(7);

        verify(clubAccessService, never()).requireManager(anyInt(), anyInt());
        verify(s3Service).deleteFile(metadata.getObjectKey());
        verify(persistenceHelper).deleteClubBannerAndPublish(eq(12), any(ClubBannerDeletedEvent.class));
    }

    private ClubBannerMetadata pendingMetadata(Integer id, Integer clubId, Integer userId, String objectKey) {
        return ClubBannerMetadata.builder()
                .id(id)
                .clubId(clubId)
                .uploadedByUserId(userId)
                .originalName("banner.png")
                .objectKey(objectKey)
                .contentType("image/png")
                .sizeBytes(4096L)
                .status(FileStatus.PENDING)
                .build();
    }
}
