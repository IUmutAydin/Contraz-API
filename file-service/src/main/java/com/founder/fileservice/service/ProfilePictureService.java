package com.founder.fileservice.service;

import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.mapper.ProfilePictureMapper;
import com.founder.fileservice.repository.ProfilePictureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProfilePictureService {

    @Lazy
    private final ProfilePictureService self;

    private final ProfilePictureRepository repository;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final ProfilePictureMapper profilePictureMapper;

    private static final int UPLOAD_URL_EXPIRY_MINUTES = 5;

    public ProfilePictureResponse requestUploadUrl(Integer userId, String fileName, String contentType, long sizeBytes) {
        String extension = fileValidator.preValidateProfilePicture(fileName, contentType, sizeBytes);
        String objectKey = userId + "/" + UUID.randomUUID() + "." + extension;

        ProfilePictureMetadata metadata = self.saveNewMetadata(userId, fileName, objectKey, contentType, sizeBytes);

        String uploadUrl = s3Service.generateProfilesPresignedUploadUrl(objectKey, contentType, sizeBytes);

        log.info("Presigned profile picture upload URL generated: fileId={}, userId={}", metadata.getId(), userId);

        return profilePictureMapper.toResponseWithUploadUrl(metadata, uploadUrl);
    }

    public void delete(Integer fileId, Integer userId) {
        ProfilePictureMetadata metadata = self.findForUpdate(fileId);

        if (!metadata.getUserId().equals(userId)) {
            throw new FileOwnershipException(fileId, userId);
        }

        String objectKey = metadata.getObjectKey();
        self.softDelete(metadata);

        s3Service.deleteProfilesFile(objectKey);

        log.info("Profile picture deleted: fileId={}, userId={}", fileId, userId);
    }

    public ProfilePictureResponse confirmProfilePicture(Integer fileId, Integer userId) {
        ProfilePictureMetadata metadata = self.findForUpdate(fileId);

        if (!metadata.getUserId().equals(userId)) {
            throw new FileOwnershipException(fileId, userId);
        }

        if (metadata.getStatus() == FileStatus.COMPLETED) {
            String downloadUrl = s3Service.generateProfilesPresignedDownloadUrl(metadata.getObjectKey());
            return profilePictureMapper.toResponseWithDownloadUrl(metadata, downloadUrl);
        }

        if (metadata.getStatus() == FileStatus.PENDING) {
            confirmPending(metadata);
            String downloadUrl = s3Service.generateProfilesPresignedDownloadUrl(metadata.getObjectKey());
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

        self.confirmPendingStatus(metadata);

        log.info("Profile picture confirmed: fileId={}", metadata.getId());
    }

    @Transactional
    public ProfilePictureMetadata saveNewMetadata(Integer userId, String fileName,
                                                   String objectKey, String contentType, long sizeBytes) {
        return repository.save(ProfilePictureMetadata.builder()
                .userId(userId)
                .originalName(fileName)
                .objectKey(objectKey)
                .contentType(contentType)
                .sizeBytes(sizeBytes)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().plus(Duration.ofMinutes(UPLOAD_URL_EXPIRY_MINUTES)))
                .build());
    }

    @Transactional
    public ProfilePictureMetadata findForUpdate(Integer fileId) {
        return repository.findByIdAndDeletedFalseForUpdate(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));
    }

    @Transactional
    public void softDelete(ProfilePictureMetadata metadata) {
        metadata.setDeleted(true);
        metadata.setStatus(FileStatus.DELETED);
        repository.save(metadata);
    }

    @Transactional
    public void confirmPendingStatus(ProfilePictureMetadata metadata) {
        metadata.setStatus(FileStatus.COMPLETED);
        repository.save(metadata);
    }
}
