package com.founder.fileservice.service.profile;

import com.founder.fileservice.dto.response.profile.ProfilePictureConfirmResponse;
import com.founder.fileservice.dto.response.profile.ProfilePictureUploadResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.event.profile.ProfilePictureDeletedEvent;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.exception.error.file.FileAccessDeniedException;
import com.founder.fileservice.exception.error.file.FileNotFoundException;
import com.founder.fileservice.exception.error.file.FileStateInvalidException;
import com.founder.fileservice.service.FilePersistenceHelper;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.S3Service;
import com.founder.fileservice.properties.S3Properties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Instant;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfilePictureService {

    private final FilePersistenceHelper persistenceHelper;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final S3Properties s3Properties;

    public ProfilePictureUploadResponse requestUploadUrl(Integer userId, String fileName, String contentType, long sizeBytes) {
        fileValidator.preValidateProfilePicture(fileName, contentType, sizeBytes);
        String objectKey = "users/" + userId + "/profile-picture";

        ProfilePictureMetadata metadata = persistenceHelper.saveNewProfilePictureMetadata(userId, fileName, objectKey, contentType, sizeBytes);

        String uploadUrl = s3Service.generatePresignedUploadUrl(metadata.getObjectKey(), contentType, sizeBytes);

        log.info("Presigned profile picture upload URL generated: fileId={}, userId={}", metadata.getId(), userId);

        return ProfilePictureUploadResponse.builder()
                .id(metadata.getId())
                .uploadUrl(uploadUrl)
                .cacheControl(s3Properties.upload().cacheControl())
                .build();
    }

    public ProfilePictureConfirmResponse confirmProfilePicture(Integer fileId, Integer userId) {
        ProfilePictureMetadata metadata = persistenceHelper.findProfilePicture(fileId);

        if (!Objects.equals(metadata.getUserId(), userId)) {
            throw new FileAccessDeniedException(fileId, userId);
        }

        if (metadata.getStatus() == FileStatus.COMPLETED) {
            String profilePictureUrl = s3Service.generateDownloadUrl(metadata.getObjectKey(), metadata.getUpdatedAt());
            return ProfilePictureConfirmResponse.builder()
                    .profilePictureUrl(profilePictureUrl)
                    .build();
        }

        if (metadata.getStatus() == FileStatus.PENDING) {
            String profilePictureUrl = confirmPending(metadata);
            return ProfilePictureConfirmResponse.builder()
                    .profilePictureUrl(profilePictureUrl)
                    .build();
        }

        throw new FileStateInvalidException(metadata.getId());
    }

    public void deleteProfilePicture(Integer userId) {
        var metadata = persistenceHelper.findActiveProfilePicture(userId);
        if (metadata.isEmpty()) {
            return;
        }

        ProfilePictureMetadata current = metadata.get();
        s3Service.deleteFile(current.getObjectKey());
        persistenceHelper.deleteProfilePictureAndPublish(current.getId(),
                new ProfilePictureDeletedEvent(userId));
        log.info("Profile picture deleted: fileId={}, userId={}", current.getId(), userId);
    }

    private String confirmPending(ProfilePictureMetadata metadata) {
        try {
            s3Service.headObject(metadata.getObjectKey());
        } catch (NoSuchKeyException e) {
            log.warn("Profile picture not found in S3: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
            throw new FileNotFoundException(metadata.getId());
        }

        Instant updatedAt = Instant.now();
        String profilePictureUrl = s3Service.generateDownloadUrl(metadata.getObjectKey(), updatedAt);
        ProfilePictureUploadedEvent event = new ProfilePictureUploadedEvent(metadata.getUserId(), profilePictureUrl);
        boolean published = persistenceHelper.confirmProfilePictureAndPublish(metadata.getId(), event, updatedAt);

        if (published) {
            log.info("Profile picture confirmed: fileId={}, userId={}", metadata.getId(), metadata.getUserId());
        } else {
            log.info("Profile picture already confirmed by concurrent request: fileId={}", metadata.getId());
        }
        return profilePictureUrl;
    }
}
