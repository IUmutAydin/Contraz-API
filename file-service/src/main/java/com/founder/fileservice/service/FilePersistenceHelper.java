package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.exception.error.club.ClubBannerNotFoundException;
import com.founder.fileservice.exception.error.profile.FileNotFoundException;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.repository.club.ClubBannerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Component
@RequiredArgsConstructor
public class FilePersistenceHelper {

    private static final int UPLOAD_URL_EXPIRY_MINUTES = 5;

    private final ProfilePictureRepository profilePictureRepository;
    private final ClubBannerRepository clubBannerRepository;
    private final OutboxHelper outboxHelper;

    @Transactional
    public ProfilePictureMetadata saveNewProfilePictureMetadata(Integer userId, String fileName,
                                                                 String objectKey, String contentType, long sizeBytes) {
        return profilePictureRepository.save(ProfilePictureMetadata.builder()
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
    public ProfilePictureMetadata findProfilePicture(Integer fileId) {
        return profilePictureRepository.findByIdAndDeletedFalse(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));
    }

    @Transactional
    public boolean confirmProfilePictureAndPublish(Integer fileId, ProfilePictureUploadedEvent event) {
        int updated = profilePictureRepository.updateStatusToCompletedIfPending(fileId);
        if (updated == 0) {
            return false;
        }
        outboxHelper.saveOutbox(String.valueOf(event.userId()), "profile-picture",
                EventType.PROFILE_PICTURE_UPLOADED, event);
        return true;
    }

    @Transactional
    public void markProfilePictureAsFailed(Integer id) {
        profilePictureRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            m.setStatus(FileStatus.FAILED);
            profilePictureRepository.save(m);
        });
    }

    @Transactional
    public void softDeleteProfilePictureById(Integer id) {
        profilePictureRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            profilePictureRepository.save(m);
        });
    }

    @Transactional
    public ClubBannerMetadata saveNewClubBannerMetadata(Integer clubId, Integer userId, String fileName,
                                                        String objectKey, String contentType, long sizeBytes) {
        return clubBannerRepository.save(ClubBannerMetadata.builder()
                .clubId(clubId)
                .uploadedByUserId(userId)
                .originalName(fileName)
                .objectKey(objectKey)
                .contentType(contentType)
                .sizeBytes(sizeBytes)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().plus(Duration.ofMinutes(UPLOAD_URL_EXPIRY_MINUTES)))
                .build());
    }

    @Transactional
    public ClubBannerMetadata findClubBanner(Integer fileId) {
        return clubBannerRepository.findByIdAndDeletedFalse(fileId)
                .orElseThrow(() -> new ClubBannerNotFoundException(fileId));
    }

    @Transactional
    public boolean confirmClubBannerAndPublish(Integer fileId, ClubBannerUploadedEvent event) {
        int updated = clubBannerRepository.updateStatusToCompletedIfPending(fileId);
        if (updated == 0) return false;
        outboxHelper.saveOutbox(String.valueOf(event.clubId()), "club-banner",
                EventType.CLUB_BANNER_UPLOADED, event);
        return true;
    }

    @Transactional
    public void markClubBannerAsFailed(Integer id) {
        clubBannerRepository.findById(id).ifPresent(metadata -> {
            metadata.setDeleted(true);
            metadata.setStatus(FileStatus.FAILED);
            clubBannerRepository.save(metadata);
        });
    }

    @Transactional
    public void softDeleteClubBannerById(Integer id) {
        clubBannerRepository.findById(id).ifPresent(metadata -> {
            metadata.setDeleted(true);
            metadata.setStatus(FileStatus.DELETED);
            clubBannerRepository.save(metadata);
        });
    }
}
