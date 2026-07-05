package com.founder.fileservice.unit.service;

import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.event.ProfilePictureUploadedEvent;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.mapper.ProfilePictureMapper;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.ProfilePictureService;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProfilePictureServiceTest {

    @Mock private FilePersistenceHelper persistenceHelper;
    @Mock private S3Service s3Service;
    @Mock private FileValidator fileValidator;
    @Mock private ProfilePictureMapper profilePictureMapper;
    @Mock private FileCleanupService fileCleanupService;

    @InjectMocks private ProfilePictureService profilePictureService;

    private static final Integer USER_ID = 1;
    private static final Integer FILE_ID = 1;
    private static final String FILE_NAME = "avatar.png";
    private static final String CONTENT_TYPE = "image/png";
    private static final long SIZE_BYTES = 2048L;

    private ProfilePictureMetadata buildPendingMetadata() {
        return ProfilePictureMetadata.builder()
                .id(FILE_ID)
                .userId(USER_ID)
                .originalName(FILE_NAME)
                .objectKey("1/uuid.png")
                .contentType(CONTENT_TYPE)
                .sizeBytes(SIZE_BYTES)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    private ProfilePictureMetadata buildCompletedMetadata() {
        return ProfilePictureMetadata.builder()
                .id(FILE_ID)
                .userId(USER_ID)
                .originalName(FILE_NAME)
                .objectKey("1/uuid.png")
                .contentType(CONTENT_TYPE)
                .sizeBytes(SIZE_BYTES)
                .status(FileStatus.COMPLETED)
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    @Test
    void requestUploadUrl_validImage_returnsUploadUrl() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn(buildPendingMetadata());
        when(s3Service.generateProfilesPresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");
        when(profilePictureMapper.toResponseWithUploadUrl(any(ProfilePictureMetadata.class), eq("http://profiles-upload-url")))
                .thenReturn(ProfilePictureResponse.builder()
                        .id(FILE_ID).userId(USER_ID)
                        .uploadUrl("http://profiles-upload-url").status("PENDING").build());

        var result = profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        assertThat(result.uploadUrl()).isEqualTo("http://profiles-upload-url");
        assertThat(result.id()).isEqualTo(FILE_ID);
    }

    @Test
    void requestUploadUrl_validatesProfilePicture() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn(buildPendingMetadata());
        when(s3Service.generateProfilesPresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");
        when(profilePictureMapper.toResponseWithUploadUrl(any(ProfilePictureMetadata.class), anyString()))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).build());

        profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        verify(fileValidator).preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES);
    }

    @Test
    void requestUploadUrl_usesProfilesBucket() {
        when(fileValidator.preValidateProfilePicture(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(persistenceHelper.saveNewProfilePictureMetadata(eq(USER_ID), eq(FILE_NAME), anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn(buildPendingMetadata());
        when(s3Service.generateProfilesPresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://profiles-upload-url");
        when(profilePictureMapper.toResponseWithUploadUrl(any(ProfilePictureMetadata.class), anyString()))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).build());

        profilePictureService.requestUploadUrl(USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        verify(s3Service).generateProfilesPresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES));
        verify(s3Service, never()).generatePresignedUploadUrl(anyString(), anyString(), anyLong());
    }

    @Test
    void confirmProfilePicture_pendingFile_completes() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);
        when(s3Service.headProfilesObject(metadata.getObjectKey())).thenReturn(mock(HeadObjectResponse.class));
        when(s3Service.generateProfilesDownloadUrl(metadata.getObjectKey())).thenReturn("http://profiles-download-url");
        when(profilePictureMapper.toResponseWithDownloadUrl(any(ProfilePictureMetadata.class), eq("http://profiles-download-url")))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).downloadUrl("http://profiles-download-url").status("COMPLETED").build());

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.downloadUrl()).isEqualTo("http://profiles-download-url");

        var captor = ArgumentCaptor.forClass(ProfilePictureUploadedEvent.class);
        verify(persistenceHelper).confirmProfilePictureAndPublish(eq(metadata), captor.capture());
        var event = captor.getValue();
        assertThat(event.userId()).isEqualTo(USER_ID);
        assertThat(event.profilePictureUrl()).isEqualTo("http://profiles-download-url");
        assertThat(event.objectKey()).isEqualTo(metadata.getObjectKey());

        verify(fileCleanupService).cleanupOtherProfilePictures(USER_ID, FILE_ID);
    }

    @Test
    void confirmProfilePicture_alreadyCompleted_returnsDownloadUrl() {
        var metadata = buildCompletedMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);
        when(s3Service.generateProfilesDownloadUrl(metadata.getObjectKey())).thenReturn("http://profiles-download-url");
        when(profilePictureMapper.toResponseWithDownloadUrl(metadata, "http://profiles-download-url"))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).downloadUrl("http://profiles-download-url").status("COMPLETED").build());

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.downloadUrl()).isEqualTo("http://profiles-download-url");
        verify(s3Service, never()).headProfilesObject(anyString());
        verify(persistenceHelper, never()).confirmProfilePictureAndPublish(any(ProfilePictureMetadata.class), any(ProfilePictureUploadedEvent.class));
        verify(fileCleanupService, never()).cleanupOtherProfilePictures(anyInt(), anyInt());
    }

    @Test
    void confirmProfilePicture_s3NotFound_throwsFileNotFoundException() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);
        when(s3Service.headProfilesObject(metadata.getObjectKey())).thenThrow(NoSuchKeyException.builder().build());

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);

        verify(persistenceHelper, never()).confirmProfilePictureAndPublish(any(ProfilePictureMetadata.class), any(ProfilePictureUploadedEvent.class));
    }

    @Test
    void confirmProfilePicture_notOwner_throwsFileOwnership() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, 999))
                .isInstanceOf(FileOwnershipException.class);

        verify(s3Service, never()).headProfilesObject(anyString());
    }

    @Test
    void confirmProfilePicture_notFound_throwsFileNotFoundException() {
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID))
                .thenThrow(new FileNotFoundException(FILE_ID));

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void delete_owner_succeeds() {
        var metadata = buildCompletedMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);

        profilePictureService.delete(FILE_ID, USER_ID);

        verify(persistenceHelper).softDeleteProfilePicture(metadata);
        verify(s3Service).deleteProfilesFile(metadata.getObjectKey());
    }

    @Test
    void delete_notOwner_throwsFileOwnership() {
        var metadata = buildCompletedMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);

        assertThatThrownBy(() -> profilePictureService.delete(FILE_ID, 999))
                .isInstanceOf(FileOwnershipException.class);

        verify(persistenceHelper, never()).softDeleteProfilePicture(any(ProfilePictureMetadata.class));
        verify(s3Service, never()).deleteProfilesFile(anyString());
    }

    @Test
    void delete_notFound_throwsFileNotFoundException() {
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID))
                .thenThrow(new FileNotFoundException(FILE_ID));

        assertThatThrownBy(() -> profilePictureService.delete(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void confirmProfilePicture_pendingFile_cleansUpOtherProfilePictures() {
        var metadata = buildPendingMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);
        when(s3Service.headProfilesObject(metadata.getObjectKey())).thenReturn(mock(HeadObjectResponse.class));
        when(s3Service.generateProfilesDownloadUrl(metadata.getObjectKey())).thenReturn("http://download-url");
        when(profilePictureMapper.toResponseWithDownloadUrl(any(ProfilePictureMetadata.class), eq("http://download-url")))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).downloadUrl("http://download-url").status("COMPLETED").build());

        profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        verify(persistenceHelper).confirmProfilePictureAndPublish(eq(metadata), any(ProfilePictureUploadedEvent.class));
        verify(fileCleanupService).cleanupOtherProfilePictures(USER_ID, FILE_ID);
    }

    @Test
    void confirmProfilePicture_alreadyCompleted_doesNotCleanUpOtherPictures() {
        var metadata = buildCompletedMetadata();
        when(persistenceHelper.findProfilePictureForUpdate(FILE_ID)).thenReturn(metadata);
        when(s3Service.generateProfilesDownloadUrl(metadata.getObjectKey())).thenReturn("http://download-url");
        when(profilePictureMapper.toResponseWithDownloadUrl(metadata, "http://download-url"))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).downloadUrl("http://download-url").status("COMPLETED").build());

        profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        verify(fileCleanupService, never()).cleanupOtherProfilePictures(anyInt(), anyInt());
    }
}
