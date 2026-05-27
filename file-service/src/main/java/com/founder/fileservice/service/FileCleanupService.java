package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.repository.DebateFileMetadataRepository;
import com.founder.fileservice.repository.ProfilePictureRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileCleanupService {

    @Lazy
    private final FileCleanupService self;
    private final DebateFileMetadataRepository debateFileRepository;
    private final ProfilePictureRepository profilePictureRepository;
    private final S3Service s3Service;
    private final S3Properties s3Properties;

    public void cleanupExpiredPendingFiles() {
        int batchSize = s3Properties.cleanup().batchSize();
        Instant now = Instant.now();
        Pageable pageable = PageRequest.of(0, batchSize);

        var expiredDebateFiles = debateFileRepository.findExpiredByStatus(FileStatus.PENDING, now, pageable);
        for (var metadata : expiredDebateFiles) {
            safeDeleteFromS3(metadata.getObjectKey(), false);
            self.markAsFailedDebateFile(metadata.getId());
            log.info("Cleaned up expired pending debate file: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        var expiredProfilePictures = profilePictureRepository.findExpiredByStatus(FileStatus.PENDING, now, pageable);
        for (var metadata : expiredProfilePictures) {
            safeDeleteFromS3(metadata.getObjectKey(), true);
            self.markAsFailedProfilePicture(metadata.getId());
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
            self.softDeleteDebateFile(metadata.getId());
            log.info("Cleaned up failed debate file: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        var failedProfilePictures = profilePictureRepository.findAllFailed(pageable);
        for (var metadata : failedProfilePictures) {
            safeDeleteFromS3(metadata.getObjectKey(), true);
            self.softDeleteProfilePicture(metadata.getId());
            log.info("Cleaned up failed profile picture: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
        }

        int total = failedDebateFiles.size() + failedProfilePictures.size();
        if (total > 0) {
            log.info("Cleaned up {} failed files (debate={}, profile={})",
                    total, failedDebateFiles.size(), failedProfilePictures.size());
        }
    }

    @Transactional
    public void markAsFailedDebateFile(Integer id) {
        debateFileRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            m.setStatus(FileStatus.FAILED);
            debateFileRepository.save(m);
        });
    }

    @Transactional
    public void markAsFailedProfilePicture(Integer id) {
        profilePictureRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            m.setStatus(FileStatus.FAILED);
            profilePictureRepository.save(m);
        });
    }

    @Transactional
    public void softDeleteDebateFile(Integer id) {
        debateFileRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            debateFileRepository.save(m);
        });
    }

    @Transactional
    public void softDeleteProfilePicture(Integer id) {
        profilePictureRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            profilePictureRepository.save(m);
        });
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
