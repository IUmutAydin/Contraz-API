package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.repository.DebateFileMetadataRepository;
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

    private final DebateFileMetadataRepository debateFileRepository;
    private final ProfilePictureRepository profilePictureRepository;
    private final FilePersistenceHelper persistenceHelper;
    private final S3Service s3Service;
    private final S3Properties s3Properties;

    public void cleanupExpiredPendingFiles() {
        int batchSize = s3Properties.cleanup().batchSize();
        Instant now = Instant.now();
        Pageable pageable = PageRequest.of(0, batchSize);

        var expiredDebateFiles = debateFileRepository.findExpiredByStatus(FileStatus.PENDING, now, pageable);
        for (var metadata : expiredDebateFiles) {
            safeDeleteFromS3(metadata.getObjectKey(), false);
            persistenceHelper.markDebateFileAsFailed(metadata.getId());
            log.info("Cleaned up expired pending debate file: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        var expiredProfilePictures = profilePictureRepository.findExpiredByStatus(FileStatus.PENDING, now, pageable);
        for (var metadata : expiredProfilePictures) {
            safeDeleteFromS3(metadata.getObjectKey(), true);
            persistenceHelper.markProfilePictureAsFailed(metadata.getId());
            log.info("Cleaned up expired pending profile picture: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        int total = expiredDebateFiles.size() + expiredProfilePictures.size();
        if (total > 0) {
            log.info("Cleaned up {} expired pending files (debate={}, profile={})",
                    total, expiredDebateFiles.size(), expiredProfilePictures.size());
        }
    }

    public void cleanupFailedFiles() {
        int batchSize = s3Properties.cleanup().batchSize();
        Pageable pageable = PageRequest.of(0, batchSize);

        var failedDebateFiles = debateFileRepository.findAllFailed(pageable);
        for (var metadata : failedDebateFiles) {
            safeDeleteFromS3(metadata.getObjectKey(), false);
            persistenceHelper.softDeleteDebateFileById(metadata.getId());
            log.info("Cleaned up failed debate file: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        var failedProfilePictures = profilePictureRepository.findAllFailed(pageable);
        for (var metadata : failedProfilePictures) {
            safeDeleteFromS3(metadata.getObjectKey(), true);
            persistenceHelper.softDeleteProfilePictureById(metadata.getId());
            log.info("Cleaned up failed profile picture: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        int total = failedDebateFiles.size() + failedProfilePictures.size();
        if (total > 0) {
            log.info("Cleaned up {} failed files (debate={}, profile={})",
                    total, failedDebateFiles.size(), failedProfilePictures.size());
        }
    }

    public void cleanupProfilePicturesByUserId(Integer userId) {
        List<ProfilePictureMetadata> pictures = profilePictureRepository.findAllByUserIdAndDeletedFalse(userId);
        for (var picture : pictures) {
            safeDeleteFromS3(picture.getObjectKey(), true);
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
                safeDeleteFromS3(picture.getObjectKey(), true);
                persistenceHelper.softDeleteProfilePictureById(picture.getId());
                log.info("Cleaned up old profile picture: fileId={}, userId={}", picture.getId(), userId);
            }
        }
    }

    private void safeDeleteFromS3(String objectKey, boolean isProfile) {
        try {
            if (isProfile) {
                s3Service.deleteProfilesFile(objectKey);
            } else {
                s3Service.deleteFile(objectKey);
            }
        } catch (Exception e) {
            log.warn("Failed to delete S3 object (may not exist): objectKey={}, error={}", objectKey, e.getMessage());
        }
    }
}
