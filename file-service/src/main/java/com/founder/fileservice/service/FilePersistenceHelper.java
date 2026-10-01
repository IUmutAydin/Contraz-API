package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.club.ClubBannerDeletedEvent;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.event.profile.ProfilePictureDeletedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.exception.error.file.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.repository.club.ClubBannerRepository;
import com.founder.fileservice.repository.club.ClubMembershipAccessRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FilePersistenceHelper {

    private static final int UPLOAD_URL_EXPIRY_MINUTES = 5;

    private final ProfilePictureRepository profilePictureRepository;
    private final ClubBannerRepository clubBannerRepository;
    private final ClubMembershipAccessRepository clubMembershipAccessRepository;
    private final OutboxHelper outboxHelper;

    @Transactional
    public ProfilePictureMetadata saveNewProfilePictureMetadata(Integer userId, String fileName,
                                                                 String objectKey, String contentType, long sizeBytes) {
        ProfilePictureMetadata metadata = profilePictureRepository
                .findFirstByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId)
                .or(() -> profilePictureRepository.findFirstByUserIdOrderByCreatedAtDesc(userId))
                .orElseGet(() -> ProfilePictureMetadata.builder()
                        .userId(userId)
                        .originalName(fileName)
                        .objectKey(objectKey)
                        .contentType(contentType)
                        .sizeBytes(sizeBytes)
                        .build());
        metadata.setOriginalName(fileName);
        metadata.setContentType(contentType);
        metadata.setSizeBytes(sizeBytes);
        metadata.setStatus(FileStatus.PENDING);
        metadata.setDeleted(false);
        metadata.setExpiresAt(Instant.now().plus(Duration.ofMinutes(UPLOAD_URL_EXPIRY_MINUTES)));
        return profilePictureRepository.save(metadata);
    }

    @Transactional(readOnly = true)
    public ProfilePictureMetadata findProfilePicture(Integer fileId) {
        return profilePictureRepository.findByIdAndDeletedFalse(fileId)
                .orElseThrow(() -> new FileException(BusinessErrorCodes.FILE_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Optional<ProfilePictureMetadata> findActiveProfilePicture(Integer userId) {
        return profilePictureRepository.findFirstByUserIdAndDeletedFalseOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public boolean confirmProfilePictureAndPublish(Integer fileId, ProfilePictureUploadedEvent event,
                                                   Instant updatedAt) {
        int updated = profilePictureRepository.updateStatusToCompletedIfPending(fileId, updatedAt);
        if (updated == 0) {
            return false;
        }
        outboxHelper.saveOutbox(String.valueOf(event.userId()), "profile-picture",
                EventType.PROFILE_PICTURE_UPLOADED, event);
        return true;
    }

    @Transactional
    public void markProfilePictureAsFailed(Integer id) {
        profilePictureRepository.markAsFailed(id);
    }

    @Transactional
    public boolean deleteProfilePictureAndPublish(Integer id, ProfilePictureDeletedEvent event) {
        return profilePictureRepository.findByIdAndDeletedFalse(id)
                .map(metadata -> {
                    metadata.setDeleted(true);
                    metadata.setStatus(FileStatus.DELETED);
                    profilePictureRepository.save(metadata);
                    outboxHelper.saveOutbox(String.valueOf(event.userId()), "profile-picture",
                            EventType.PROFILE_PICTURE_DELETED, event);
                    return true;
                })
                .orElse(false);
    }

    @Transactional
    public void softDeleteProfilePictureById(Integer id) {
        profilePictureRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            m.setStatus(FileStatus.DELETED);
            profilePictureRepository.save(m);
        });
    }

    @Transactional
    public void deleteUserOwnedData(Integer userId) {
        clubMembershipAccessRepository.deleteAllByUserId(userId);
    }

    @Transactional
    public ClubBannerMetadata saveNewClubBannerMetadata(Integer clubId, Integer userId, String fileName,
                                                        String objectKey, String contentType, long sizeBytes) {
        ClubBannerMetadata metadata = clubBannerRepository
                .findFirstByClubIdAndDeletedFalseOrderByCreatedAtDesc(clubId)
                .or(() -> clubBannerRepository.findFirstByClubIdOrderByCreatedAtDesc(clubId))
                .orElseGet(() -> ClubBannerMetadata.builder()
                        .clubId(clubId)
                        .uploadedByUserId(userId)
                        .originalName(fileName)
                        .objectKey(objectKey)
                        .contentType(contentType)
                        .sizeBytes(sizeBytes)
                        .build());
        metadata.setUploadedByUserId(userId);
        metadata.setOriginalName(fileName);
        metadata.setContentType(contentType);
        metadata.setSizeBytes(sizeBytes);
        metadata.setStatus(FileStatus.PENDING);
        metadata.setDeleted(false);
        metadata.setExpiresAt(Instant.now().plus(Duration.ofMinutes(UPLOAD_URL_EXPIRY_MINUTES)));
        return clubBannerRepository.save(metadata);
    }

    @Transactional(readOnly = true)
    public ClubBannerMetadata findClubBanner(Integer fileId) {
        return clubBannerRepository.findByIdAndDeletedFalse(fileId)
                .orElseThrow(() -> new FileException(BusinessErrorCodes.FILE_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Optional<ClubBannerMetadata> findActiveClubBanner(Integer clubId) {
        return clubBannerRepository.findFirstByClubIdAndDeletedFalseOrderByCreatedAtDesc(clubId);
    }

    @Transactional
    public boolean confirmClubBannerAndPublish(Integer fileId, ClubBannerUploadedEvent event, Instant updatedAt) {
        int updated = clubBannerRepository.updateStatusToCompletedIfPending(fileId, updatedAt);
        if (updated == 0) return false;
        outboxHelper.saveOutbox(String.valueOf(event.clubId()), "club-banner",
                EventType.CLUB_BANNER_UPLOADED, event);
        return true;
    }

    @Transactional
    public boolean deleteClubBannerAndPublish(Integer id, ClubBannerDeletedEvent event) {
        return clubBannerRepository.findByIdAndDeletedFalse(id)
                .map(metadata -> {
                    metadata.setDeleted(true);
                    metadata.setStatus(FileStatus.DELETED);
                    clubBannerRepository.save(metadata);
                    outboxHelper.saveOutbox(String.valueOf(event.clubId()), "club-banner",
                            EventType.CLUB_BANNER_DELETED, event);
                    return true;
                })
                .orElse(false);
    }


    @Transactional
    public void markClubBannerAsFailed(Integer id) {
        clubBannerRepository.markAsFailed(id);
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
