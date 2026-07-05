package com.founder.fileservice.service;

import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.event.ProfilePictureUploadedEvent;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.mapper.ProfilePictureMapper;
import com.founder.fileservice.repository.ProfilePictureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfilePictureService {

    private final ProfilePictureRepository repository;
    private final FilePersistenceHelper persistenceHelper;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final ProfilePictureMapper profilePictureMapper;
    private final FileCleanupService fileCleanupService;

    public ProfilePictureResponse requestUploadUrl(Integer userId, String fileName, String contentType, long sizeBytes) {
        String extension = fileValidator.preValidateProfilePicture(fileName, contentType, sizeBytes);
        String objectKey = userId + "/" + UUID.randomUUID() + "." + extension;

        ProfilePictureMetadata metadata = persistenceHelper.saveNewProfilePictureMetadata(userId, fileName, objectKey, contentType, sizeBytes);

        String uploadUrl = s3Service.generateProfilesPresignedUploadUrl(objectKey, contentType, sizeBytes);

        log.info("Presigned profile picture upload URL generated: fileId={}, userId={}", metadata.getId(), userId);

        return profilePictureMapper.toResponseWithUploadUrl(metadata, uploadUrl);
    }

    public void delete(Integer fileId, Integer userId) {
        ProfilePictureMetadata metadata = persistenceHelper.findProfilePictureForUpdate(fileId);

        if (!metadata.getUserId().equals(userId)) {
            throw new FileOwnershipException(fileId, userId);
        }

        String objectKey = metadata.getObjectKey();
        persistenceHelper.softDeleteProfilePicture(metadata);

        s3Service.deleteProfilesFile(objectKey);

        log.info("Profile picture deleted: fileId={}, userId={}", fileId, userId);
    }

    public ProfilePictureResponse confirmProfilePicture(Integer fileId, Integer userId) {
        ProfilePictureMetadata metadata = persistenceHelper.findProfilePictureForUpdate(fileId);

        if (!metadata.getUserId().equals(userId)) {
            throw new FileOwnershipException(fileId, userId);
        }

        if (metadata.getStatus() == FileStatus.COMPLETED) {
            String downloadUrl = s3Service.generateProfilesDownloadUrl(metadata.getObjectKey());
            return profilePictureMapper.toResponseWithDownloadUrl(metadata, downloadUrl);
        }

        if (metadata.getStatus() == FileStatus.PENDING) {
            confirmPending(metadata);
            fileCleanupService.cleanupOtherProfilePictures(userId, fileId);
            String downloadUrl = s3Service.generateProfilesDownloadUrl(metadata.getObjectKey());
            return profilePictureMapper.toResponseWithDownloadUrl(metadata, downloadUrl);
        }

        throw new FileNotFoundException(metadata.getId());
    }

    private void confirmPending(ProfilePictureMetadata metadata) {
        try {
            s3Service.headProfilesObject(metadata.getObjectKey());
        } catch (NoSuchKeyException e) {
            log.warn("Profile picture not found in S3: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
            throw new FileNotFoundException(metadata.getId());
        }

        String profilePictureUrl = s3Service.generateProfilesDownloadUrl(metadata.getObjectKey());
        ProfilePictureUploadedEvent event = new ProfilePictureUploadedEvent(
                metadata.getUserId(), profilePictureUrl, metadata.getObjectKey());
        persistenceHelper.confirmProfilePictureAndPublish(metadata, event);

        log.info("Profile picture confirmed: fileId={}, userId={}", metadata.getId(), metadata.getUserId());
    }
}
