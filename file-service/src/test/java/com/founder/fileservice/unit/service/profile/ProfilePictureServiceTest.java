package com.founder.fileservice.unit.service.profile;

import com.founder.fileservice.dto.response.profile.ProfilePictureConfirmResponse;
import com.founder.fileservice.dto.response.profile.ProfilePictureUploadResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.event.profile.ProfilePictureDeletedEvent;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.exception.error.file.FileAccessDeniedException;
import com.founder.fileservice.exception.error.file.FileNotFoundException;
import com.founder.fileservice.exception.error.file.FileStateInvalidException;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.profile.ProfilePictureService;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfilePictureServiceTest {

    private static final String CACHE_CONTROL = "public, max-age=31536000, immutable";

    @Mock private FilePersistenceHelper persistenceHelper;
    @Mock private S3Service s3Service;
    @Mock private FileValidator fileValidator;
    @Mock private S3Properties s3Properties;
    @Mock private S3Properties.Upload uploadProperties;

    @InjectMocks private ProfilePictureService profilePictureService;

    private static final Integer USER_ID = 1;
    private static final Integer FILE_ID = 1;
    private static final String FILE_NAME = "avatar.png";
    private static final String CONTENT_TYPE = "image/png";
    private static final long SIZE_BYTES = 2048L;

    @BeforeEach
    void setUp() {
        lenient().when(s3Properties.upload()).thenReturn(uploadProperties);
        lenient().when(uploadProperties.cacheControl()).thenReturn(CACHE_CONTROL);
    }

    private ProfilePictureMetadata buildPendingMetadata() {
        return ProfilePictureMetadata.builder()
                .id(FILE_ID)
                .userId(USER_ID)
                .originalName(FILE_NAME)
                .objectKey("users/1/profile-picture")
                .contentType(CONTENT_TYPE)
                .sizeBytes(SIZE_BYTES)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    private ProfilePictureMetadata buildCompletedMetadata() {
        var metadata = ProfilePictureMetadata.builder()
                .id(FILE_ID)
                .userId(USER_ID)
                .originalName(FILE_NAME)
                .objectKey("users/1/profile-picture")
                .contentType(CONTENT_TYPE)
                .sizeBytes(SIZE_BYTES)
                .status(FileStatus.COMPLETED)
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
        metadata.setUpdatedAt(Instant.parse("2026-08-31T10:30:00Z"));
        return metadata;
    }

    @Test
    void requestUploadUrl_validImage_returnsUploadUrl() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn(buildPendingMetadata());
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");

        var result = profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        assertThat(result.uploadUrl()).isEqualTo("http://profiles-upload-url");
        assertThat(result.cacheControl()).isEqualTo(CACHE_CONTROL);
        assertThat(result.id()).isEqualTo(FILE_ID);
    }

    @Test
    void requestUploadUrl_validatesProfilePicture() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn(buildPendingMetadata());
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");

        profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        verify(fileValidator).preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES);
    }

    @Test
    void requestUploadUrl_usesProfilesBucket() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn(buildPendingMetadata());
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");

        profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        verify(s3Service).generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES));
    }

    @Test
    void requestUploadUrl_usesStableProfilePictureObjectKey() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(),
                eq(CONTENT_TYPE), eq(SIZE_BYTES))).thenReturn(buildPendingMetadata());
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");

        profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        var keyCaptor = ArgumentCaptor.forClass(String.class);
        verify(persistenceHelper).saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME),
                keyCaptor.capture(), eq(CONTENT_TYPE), eq(SIZE_BYTES));
        assertThat(keyCaptor.getValue()).isEqualTo("users/1/profile-picture");
        verify(s3Service).generatePresignedUploadUrl("users/1/profile-picture", CONTENT_TYPE, SIZE_BYTES);
    }

    @Test
    void confirmProfilePicture_pendingFile_completes() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePicture(FILE_ID)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(mock(HeadObjectResponse.class));
        when(s3Service.generateDownloadUrl(eq(metadata.getObjectKey()), any(Instant.class)))
                .thenReturn("http://profiles-download-url");
        when(persistenceHelper.confirmProfilePictureAndPublish(eq(FILE_ID), any(ProfilePictureUploadedEvent.class),
                any(Instant.class))).thenReturn(true);

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.profilePictureUrl()).isEqualTo("http://profiles-download-url");

        var captor = ArgumentCaptor.forClass(ProfilePictureUploadedEvent.class);
        verify(persistenceHelper).confirmProfilePictureAndPublish(eq(FILE_ID), captor.capture(), any(Instant.class));
        var event = captor.getValue();
        assertThat(event.userId()).isEqualTo(USER_ID);
        assertThat(event.profilePictureUrl()).isEqualTo("http://profiles-download-url");

    }

    @Test
    void confirmProfilePicture_alreadyCompleted_returnsProfilePictureUrl() {
        var metadata = buildCompletedMetadata();
        when(persistenceHelper.findProfilePicture(FILE_ID)).thenReturn(metadata);
        when(s3Service.generateDownloadUrl(metadata.getObjectKey(), metadata.getUpdatedAt()))
                .thenReturn("http://profiles-download-url");

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.profilePictureUrl()).isEqualTo("http://profiles-download-url");
        verify(s3Service, never()).headObject(anyString());
        verify(persistenceHelper, never()).confirmProfilePictureAndPublish(anyInt(), any(ProfilePictureUploadedEvent.class),
                any(Instant.class));
    }

    @Test
    void confirmProfilePicture_s3NotFound_throwsFileNotFoundException() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePicture(FILE_ID)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenThrow(NoSuchKeyException.builder().build());

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);

        verify(persistenceHelper, never()).confirmProfilePictureAndPublish(anyInt(), any(ProfilePictureUploadedEvent.class),
                any(Instant.class));
    }

    @Test
    void confirmProfilePicture_notOwner_throwsFileOwnership() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePicture(FILE_ID)).thenReturn(metadata);

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, 999))
                .isInstanceOf(FileAccessDeniedException.class);

        verify(s3Service, never()).headObject(anyString());
    }

    @Test
    void confirmProfilePicture_notFound_throwsFileNotFoundException() {
        when(persistenceHelper.findProfilePicture(FILE_ID))
                .thenThrow(new FileNotFoundException(FILE_ID));

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void confirmProfilePicture_failedFile_throwsFileStateInvalidException() {
        var metadata = buildPendingMetadata();
        metadata.setStatus(FileStatus.FAILED);
        when(persistenceHelper.findProfilePicture(FILE_ID)).thenReturn(metadata);

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileStateInvalidException.class);
    }

    @Test
    void confirmProfilePicture_pendingFile_alreadyConfirmedByConcurrentRequest_doesNotFail() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePicture(FILE_ID)).thenReturn(metadata);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(mock(HeadObjectResponse.class));
        when(s3Service.generateDownloadUrl(eq(metadata.getObjectKey()), any(Instant.class)))
                .thenReturn("http://download-url");
        when(persistenceHelper.confirmProfilePictureAndPublish(eq(FILE_ID), any(ProfilePictureUploadedEvent.class),
                any(Instant.class))).thenReturn(false);

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.profilePictureUrl()).isEqualTo("http://download-url");
        verify(persistenceHelper).confirmProfilePictureAndPublish(eq(FILE_ID), any(ProfilePictureUploadedEvent.class),
                any(Instant.class));
    }

    @Test
    void deleteProfilePicture_existingPicture_deletesObjectAndPublishesEvent() {
        var metadata = buildCompletedMetadata();
        when(persistenceHelper.findActiveProfilePicture(USER_ID)).thenReturn(Optional.of(metadata));
        when(persistenceHelper.deleteProfilePictureAndPublish(eq(FILE_ID), any(ProfilePictureDeletedEvent.class)))
                .thenReturn(true);

        profilePictureService.deleteProfilePicture(USER_ID);

        verify(s3Service).deleteFile(metadata.getObjectKey());
        var eventCaptor = ArgumentCaptor.forClass(ProfilePictureDeletedEvent.class);
        verify(persistenceHelper).deleteProfilePictureAndPublish(eq(FILE_ID), eventCaptor.capture());
        assertThat(eventCaptor.getValue().userId()).isEqualTo(USER_ID);
    }

    @Test
    void deleteProfilePicture_withoutPicture_doesNothing() {
        when(persistenceHelper.findActiveProfilePicture(USER_ID)).thenReturn(Optional.empty());

        profilePictureService.deleteProfilePicture(USER_ID);

        verifyNoInteractions(s3Service);
    }
}
