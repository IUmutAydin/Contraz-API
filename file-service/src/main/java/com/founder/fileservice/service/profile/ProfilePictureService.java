package com.founder.fileservice.service.profile;

import com.founder.fileservice.dto.response.profile.ProfilePictureConfirmResponse;
import com.founder.fileservice.dto.response.profile.ProfilePictureUploadResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.exception.error.file.FileAccessDeniedException;
import com.founder.fileservice.exception.error.file.FileNotFoundException;
import com.founder.fileservice.exception.error.file.FileStateInvalidException;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.S3Service;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.util.Objects;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfilePictureService {

    private final FilePersistenceHelper persistenceHelper;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final FileCleanupService fileCleanupService;

    public ProfilePictureUploadResponse requestUploadUrl(Integer userId, String fileName, String contentType, long sizeBytes) {
        String extension = fileValidator.preValidateProfilePicture(fileName, contentType, sizeBytes);
        String objectKey = userId + "/" + UUID.randomUUID() + "." + extension;

        ProfilePictureMetadata metadata = persistenceHelper.saveNewProfilePictureMetadata(userId, fileName, objectKey, contentType, sizeBytes);

        String uploadUrl = s3Service.generateProfilesPresignedUploadUrl(objectKey, contentType, sizeBytes);

        log.info("Presigned profile picture upload URL generated: fileId={}, userId={}", metadata.getId(), userId);

        return ProfilePictureUploadResponse.builder()
                .id(metadata.getId())
                .uploadUrl(uploadUrl)
                .build();
    }

    public ProfilePictureConfirmResponse confirmProfilePicture(Integer fileId, Integer userId) {
        ProfilePictureMetadata metadata = persistenceHelper.findProfilePicture(fileId);

        if (!Objects.equals(metadata.getUserId(), userId)) {
            throw new FileAccessDeniedException(fileId, userId);
        }

        if (metadata.getStatus() == FileStatus.COMPLETED) {
            String profilePictureUrl = s3Service.generateProfilesDownloadUrl(metadata.getObjectKey());
            return ProfilePictureConfirmResponse.builder()
                    .profilePictureUrl(profilePictureUrl)
                    .build();
        }

        if (metadata.getStatus() == FileStatus.PENDING) {
            confirmPending(metadata);
            fileCleanupService.cleanupOtherProfilePictures(userId, fileId);
            String profilePictureUrl = s3Service.generateProfilesDownloadUrl(metadata.getObjectKey());
            return ProfilePictureConfirmResponse.builder()
                    .profilePictureUrl(profilePictureUrl)
                    .build();
        }

        throw new FileStateInvalidException(metadata.getId());
    }

    private void confirmPending(ProfilePictureMetadata metadata) {
        try {
            s3Service.headObject(metadata.getObjectKey());
        } catch (NoSuchKeyException e) {
            log.warn("Profile picture not found in S3: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
            throw new FileNotFoundException(metadata.getId());
        }

        String profilePictureUrl = s3Service.generateProfilesDownloadUrl(metadata.getObjectKey());
        ProfilePictureUploadedEvent event = new ProfilePictureUploadedEvent(
                metadata.getUserId(), profilePictureUrl, metadata.getObjectKey());
        boolean published = persistenceHelper.confirmProfilePictureAndPublish(metadata.getId(), event);

        if (published) {
            log.info("Profile picture confirmed: fileId={}, userId={}", metadata.getId(), metadata.getUserId());
        } else {
            log.info("Profile picture already confirmed by concurrent request: fileId={}", metadata.getId());
        }
    }
}
