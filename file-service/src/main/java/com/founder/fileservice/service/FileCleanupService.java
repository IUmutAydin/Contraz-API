package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.repository.ProfilePictureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileCleanupService {

    private final ProfilePictureRepository profilePictureRepository;
    private final FilePersistenceHelper persistenceHelper;
    private final S3Service s3Service;
    private final S3Properties s3Properties;

    public void cleanupExpiredPendingFiles() {
        int batchSize = s3Properties.cleanup().batchSize();
        Instant now = Instant.now();
        Pageable pageable = PageRequest.of(0, batchSize);

        var expiredProfilePictures = profilePictureRepository.findExpiredByStatus(FileStatus.PENDING, now, pageable);
        for (var metadata : expiredProfilePictures) {
            safeDeleteFromS3(metadata.getObjectKey());
            persistenceHelper.markProfilePictureAsFailed(metadata.getId());
            log.info("Cleaned up expired pending profile picture: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        if (!expiredProfilePictures.isEmpty()) {
            log.info("Cleaned up {} expired pending profile pictures", expiredProfilePictures.size());
        }
    }

    public void cleanupFailedFiles() {
        int batchSize = s3Properties.cleanup().batchSize();
        Pageable pageable = PageRequest.of(0, batchSize);

        var failedProfilePictures = profilePictureRepository.findAllFailed(pageable);
        for (var metadata : failedProfilePictures) {
            safeDeleteFromS3(metadata.getObjectKey());
            persistenceHelper.softDeleteProfilePictureById(metadata.getId());
            log.info("Cleaned up failed profile picture: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        if (!failedProfilePictures.isEmpty()) {
            log.info("Cleaned up {} failed profile pictures", failedProfilePictures.size());
        }
    }

    public void cleanupProfilePicturesByUserId(Integer userId) {
        List<ProfilePictureMetadata> pictures = profilePictureRepository.findAllByUserIdAndDeletedFalse(userId);
        for (var picture : pictures) {
            safeDeleteFromS3(picture.getObjectKey());
            persistenceHelper.softDeleteProfilePictureById(picture.getId());
            log.info("Cleaned up profile picture for deleted user: fileId={}, userId={}", picture.getId(), userId);
        }
        if (!pictures.isEmpty()) {
            log.info("Cleaned up {} profile pictures for deleted user: userId={}", pictures.size(), userId);
        }
    }

    public void cleanupOtherProfilePictures(Integer userId, Integer keepFileId) {
        List<ProfilePictureMetadata> pictures = profilePictureRepository.findAllByUserIdAndDeletedFalse(userId);
        for (var picture : pictures) {
            if (!picture.getId().equals(keepFileId)) {
                safeDeleteFromS3(picture.getObjectKey());
                persistenceHelper.softDeleteProfilePictureById(picture.getId());
                log.info("Cleaned up old profile picture: fileId={}, userId={}", picture.getId(), userId);
            }
        }
    }

    private void safeDeleteFromS3(String objectKey) {
        try {
            s3Service.deleteProfilesFile(objectKey);
        } catch (Exception e) {
            log.warn("Failed to delete S3 object (may not exist): objectKey={}, error={}", objectKey, e.getMessage());
        }
    }
}
