package com.founder.fileservice.service;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.ProfilePictureUploadedEvent;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.ProfilePictureRepository;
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
    public ProfilePictureMetadata findProfilePictureForUpdate(Integer fileId) {
        return profilePictureRepository.findByIdAndDeletedFalse(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));
    }

    @Transactional
    public void softDeleteProfilePicture(ProfilePictureMetadata metadata) {
        metadata.setDeleted(true);
        metadata.setStatus(FileStatus.DELETED);
        profilePictureRepository.save(metadata);
    }

    @Transactional
    public void confirmProfilePictureAndPublish(ProfilePictureMetadata metadata, ProfilePictureUploadedEvent event) {
        metadata.setStatus(FileStatus.COMPLETED);
        profilePictureRepository.save(metadata);
        outboxHelper.saveOutbox(metadata.getUserId(), EventType.PROFILE_PICTURE_UPLOADED, event);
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
}
