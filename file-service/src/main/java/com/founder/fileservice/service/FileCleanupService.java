package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.repository.club.ClubBannerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileCleanupService {

    private final ProfilePictureRepository profilePictureRepository;
    private final ClubBannerRepository clubBannerRepository;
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

        var expiredClubBanners = clubBannerRepository.findExpiredByStatus(FileStatus.PENDING, now, pageable);
        for (var metadata : expiredClubBanners) {
            safeDeleteClubBannerFromS3(metadata.getObjectKey());
            persistenceHelper.markClubBannerAsFailed(metadata.getId());
            log.info("Cleaned up expired pending club banner: fileId={}, clubId={}",
                    metadata.getId(), metadata.getClubId());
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

        var failedClubBanners = clubBannerRepository.findAllFailed(pageable);
        for (var metadata : failedClubBanners) {
            safeDeleteClubBannerFromS3(metadata.getObjectKey());
            persistenceHelper.softDeleteClubBannerById(metadata.getId());
            log.info("Cleaned up failed club banner: fileId={}, clubId={}",
                    metadata.getId(), metadata.getClubId());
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
            if (!Objects.equals(picture.getId(), keepFileId)) {
                safeDeleteFromS3(picture.getObjectKey());
                persistenceHelper.softDeleteProfilePictureById(picture.getId());
                log.info("Cleaned up old profile picture: fileId={}, userId={}", picture.getId(), userId);
            }
        }
    }

    public void cleanupOtherClubBanners(Integer clubId, Integer keepFileId) {
        List<ClubBannerMetadata> banners = clubBannerRepository.findAllByClubIdAndDeletedFalse(clubId);
        for (var banner : banners) {
            if (!Objects.equals(banner.getId(), keepFileId)) {
                safeDeleteClubBannerFromS3(banner.getObjectKey());
                persistenceHelper.softDeleteClubBannerById(banner.getId());
                log.info("Cleaned up old club banner: fileId={}, clubId={}", banner.getId(), clubId);
            }
        }
    }

    public void cleanupClubBannersByClubId(Integer clubId) {
        List<ClubBannerMetadata> banners = clubBannerRepository.findAllByClubIdAndDeletedFalse(clubId);
        for (var banner : banners) {
            safeDeleteClubBannerFromS3(banner.getObjectKey());
            persistenceHelper.softDeleteClubBannerById(banner.getId());
            log.info("Cleaned up club banner for deleted club: fileId={}, clubId={}", banner.getId(), clubId);
        }
    }

    private void safeDeleteFromS3(String objectKey) {
        try {
            s3Service.deleteProfilesFile(objectKey);
        } catch (Exception e) {
            log.warn("Failed to delete S3 object (may not exist): objectKey={}, error={}", objectKey, e.getMessage());
        }
    }

    private void safeDeleteClubBannerFromS3(String objectKey) {
        try {
            s3Service.deleteClubBannerFile(objectKey);
        } catch (Exception e) {
            log.warn("Failed to delete club banner S3 object (may not exist): objectKey={}, error={}",
                    objectKey, e.getMessage());
        }
    }
}
