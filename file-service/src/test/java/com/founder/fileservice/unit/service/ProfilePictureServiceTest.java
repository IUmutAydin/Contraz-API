package com.founder.fileservice.unit.service;

import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.mapper.ProfilePictureMapper;
import com.founder.fileservice.repository.ProfilePictureRepository;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.ProfilePictureService;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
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

    @Mock private ProfilePictureRepository repository;
    @Mock private S3Service s3Service;
    @Mock private FileValidator fileValidator;
    @Mock private ProfilePictureMapper profilePictureMapper;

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
        when(repository.save(any(ProfilePictureMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, ProfilePictureMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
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
        when(repository.save(any(ProfilePictureMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, ProfilePictureMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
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
        when(repository.save(any(ProfilePictureMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, ProfilePictureMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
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
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        when(s3Service.headProfilesObject(metadata.getObjectKey())).thenReturn(mock(HeadObjectResponse.class));
        when(repository.save(any(ProfilePictureMetadata.class))).thenAnswer(inv -> inv.getArgument(0, ProfilePictureMetadata.class));
        when(s3Service.generateProfilesPresignedDownloadUrl(metadata.getObjectKey())).thenReturn("http://profiles-download-url");
        when(profilePictureMapper.toResponseWithDownloadUrl(any(ProfilePictureMetadata.class), eq("http://profiles-download-url")))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).downloadUrl("http://profiles-download-url").status("COMPLETED").build());

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.downloadUrl()).isEqualTo("http://profiles-download-url");
        verify(repository).save(argThat(m -> m.getStatus() == FileStatus.COMPLETED));
    }

    @Test
    void confirmProfilePicture_alreadyCompleted_returnsDownloadUrl() {
        var metadata = buildCompletedMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        when(s3Service.generateProfilesPresignedDownloadUrl(metadata.getObjectKey())).thenReturn("http://profiles-download-url");
        when(profilePictureMapper.toResponseWithDownloadUrl(metadata, "http://profiles-download-url"))
                .thenReturn(ProfilePictureResponse.builder().id(FILE_ID).downloadUrl("http://profiles-download-url").status("COMPLETED").build());

        var result = profilePictureService.confirmProfilePicture(FILE_ID, USER_ID);

        assertThat(result.downloadUrl()).isEqualTo("http://profiles-download-url");
        verify(s3Service, never()).headProfilesObject(anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void confirmProfilePicture_s3NotFound_throwsFileNotFoundException() {
        var metadata = buildPendingMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        when(s3Service.headProfilesObject(metadata.getObjectKey())).thenThrow(NoSuchKeyException.builder().build());

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void confirmProfilePicture_notOwner_throwsFileOwnership() {
        var metadata = buildPendingMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, 999))
                .isInstanceOf(FileOwnershipException.class);

        verify(s3Service, never()).headProfilesObject(anyString());
    }

    @Test
    void confirmProfilePicture_notFound_throwsFileNotFoundException() {
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profilePictureService.confirmProfilePicture(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void delete_owner_succeeds() {
        var metadata = buildCompletedMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        when(repository.save(any(ProfilePictureMetadata.class))).thenAnswer(inv -> inv.getArgument(0, ProfilePictureMetadata.class));

        profilePictureService.delete(FILE_ID, USER_ID);

        verify(repository).save(argThat(m ->
                m.isDeleted() && m.getStatus() == FileStatus.DELETED
        ));
        verify(s3Service).deleteProfilesFile(metadata.getObjectKey());
    }

    @Test
    void delete_notOwner_throwsFileOwnership() {
        var metadata = buildCompletedMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));

        assertThatThrownBy(() -> profilePictureService.delete(FILE_ID, 999))
                .isInstanceOf(FileOwnershipException.class);

        verify(repository, never()).save(any());
        verify(s3Service, never()).deleteProfilesFile(anyString());
    }

    @Test
    void delete_notFound_throwsFileNotFoundException() {
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profilePictureService.delete(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }
}
