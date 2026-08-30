package com.founder.fileservice.unit.service.club;

import com.founder.fileservice.dto.request.club.ClubBannerUploadRequest;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.exception.error.club.ClubAccessDeniedException;
import com.founder.fileservice.exception.error.club.ClubBannerAccessDeniedException;
import com.founder.fileservice.exception.error.club.ClubBannerNotFoundException;
import com.founder.fileservice.exception.error.club.ClubBannerStateInvalidException;
import com.founder.fileservice.service.club.ClubAccessService;
import com.founder.fileservice.service.club.ClubBannerService;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubBannerServiceTest {

    @Mock
    private FilePersistenceHelper persistenceHelper;

    @Mock
    private ClubAccessService clubAccessService;

    @Mock
    private S3Service s3Service;

    @Mock
    private FileValidator fileValidator;

    @Mock
    private FileCleanupService fileCleanupService;

    @InjectMocks
    private ClubBannerService clubBannerService;

    @Test
    void requestUploadUrl_manager_createsPendingMetadataAndPresignedUrl() {
        var request = new ClubBannerUploadRequest("banner.png", "image/png", 4096L);
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/banner.png");
        when(fileValidator.preValidate("banner.png", "image/png", 4096L)).thenReturn("png");
        when(persistenceHelper.saveNewClubBannerMetadata(eq(7), eq(1), eq("banner.png"),
                anyString(), eq("image/png"), eq(4096L))).thenReturn(metadata);
        when(s3Service.generateClubBannerPresignedUploadUrl(anyString(), eq("image/png"), eq(4096L)))
                .thenReturn("http://upload-url");

        var result = clubBannerService.requestUploadUrl(7, 1, request);

        assertThat(result.id()).isEqualTo(12);
        assertThat(result.uploadUrl()).isEqualTo("http://upload-url");
        var objectKeyCaptor = ArgumentCaptor.forClass(String.class);
        verify(persistenceHelper).saveNewClubBannerMetadata(eq(7), eq(1), eq("banner.png"),
                objectKeyCaptor.capture(), eq("image/png"), eq(4096L));
        assertThat(objectKeyCaptor.getValue()).startsWith("clubs/7/").endsWith(".png");
    }

    @Test
    void requestUploadUrl_nonManager_deniesBeforeCreatingMetadata() {
        var request = new ClubBannerUploadRequest("banner.png", "image/png", 4096L);
        doThrow(new ClubAccessDeniedException("User 2 does not have manager access to club 7"))
                .when(clubAccessService).requireManager(7, 2);

        assertThatThrownBy(() -> clubBannerService.requestUploadUrl(7, 2, request))
                .isInstanceOf(ClubAccessDeniedException.class);

        verify(persistenceHelper, never()).saveNewClubBannerMetadata(
                anyInt(), anyInt(), anyString(), anyString(), anyString(), anyLong());
        verify(s3Service, never()).generateClubBannerPresignedUploadUrl(anyString(), anyString(), anyLong());
    }

    @Test
    void confirm_pendingManager_completesPublishesAndCleansOlderBanners() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/pending.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(HeadObjectResponse.builder().build());
        when(s3Service.generateClubBannerDownloadUrl(metadata.getObjectKey())).thenReturn("http://banner-url");
        when(persistenceHelper.confirmClubBannerAndPublish(eq(12), any(ClubBannerUploadedEvent.class)))
                .thenReturn(true);

        var result = clubBannerService.confirm(7, 12, 1);

        assertThat(result.bannerUrl()).isEqualTo("http://banner-url");
        var eventCaptor = ArgumentCaptor.forClass(ClubBannerUploadedEvent.class);
        verify(persistenceHelper).confirmClubBannerAndPublish(eq(12), eventCaptor.capture());
        var event = eventCaptor.getValue();
        assertThat(event.clubId()).isEqualTo(7);
        assertThat(event.fileId()).isEqualTo(12);
        assertThat(event.bannerUrl()).isEqualTo("http://banner-url");
        assertThat(event.objectKey()).isEqualTo("clubs/7/pending.png");
        verify(fileCleanupService).cleanupOtherClubBanners(7, 12);
    }

    @Test
    void confirm_completedBanner_returnsDownloadUrlWithoutRepeatingConfirmation() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/completed.png");
        metadata.setStatus(FileStatus.COMPLETED);
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.generateClubBannerDownloadUrl(metadata.getObjectKey())).thenReturn("http://banner-url");

        var result = clubBannerService.confirm(7, 12, 1);

        assertThat(result.bannerUrl()).isEqualTo("http://banner-url");
        verify(s3Service, never()).headObject(anyString());
        verify(persistenceHelper, never()).confirmClubBannerAndPublish(anyInt(), any(ClubBannerUploadedEvent.class));
        verify(fileCleanupService, never()).cleanupOtherClubBanners(anyInt(), anyInt());
    }

    @Test
    void confirm_wrongClubOrUploader_deniesBeforeS3Access() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/pending.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);

        assertThatThrownBy(() -> clubBannerService.confirm(8, 12, 1))
                .isInstanceOf(ClubBannerAccessDeniedException.class);
        assertThatThrownBy(() -> clubBannerService.confirm(7, 12, 2))
                .isInstanceOf(ClubBannerAccessDeniedException.class);

        verify(s3Service, never()).headObject(anyString());
    }

    @Test
    void confirm_missingS3Object_throwsBannerNotFound() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/missing.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey()))
                .thenThrow(NoSuchKeyException.builder().build());

        assertThatThrownBy(() -> clubBannerService.confirm(7, 12, 1))
                .isInstanceOf(ClubBannerNotFoundException.class);
        verify(persistenceHelper, never()).confirmClubBannerAndPublish(anyInt(), any(ClubBannerUploadedEvent.class));
    }

    @Test
    void confirm_nonPendingBanner_throwsStateError() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/failed.png");
        metadata.setStatus(FileStatus.FAILED);
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);

        assertThatThrownBy(() -> clubBannerService.confirm(7, 12, 1))
                .isInstanceOf(ClubBannerStateInvalidException.class);
        verify(s3Service, never()).headObject(anyString());
    }

    @Test
    void confirm_concurrentConfirmation_doesNotCleanOlderBanners() {
        var metadata = pendingMetadata(12, 7, 1, "clubs/7/pending.png");
        when(persistenceHelper.findClubBanner(12)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(HeadObjectResponse.builder().build());
        when(s3Service.generateClubBannerDownloadUrl(metadata.getObjectKey())).thenReturn("http://banner-url");
        when(persistenceHelper.confirmClubBannerAndPublish(eq(12), any(ClubBannerUploadedEvent.class)))
                .thenReturn(false);

        var result = clubBannerService.confirm(7, 12, 1);

        assertThat(result.bannerUrl()).isEqualTo("http://banner-url");
        verify(fileCleanupService, never()).cleanupOtherClubBanners(anyInt(), anyInt());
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
