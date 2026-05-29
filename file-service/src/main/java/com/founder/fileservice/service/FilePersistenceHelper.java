package com.founder.fileservice.service;

import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.mapper.DebateFileMapper;
import com.founder.fileservice.repository.DebateFileMetadataRepository;
import com.founder.fileservice.repository.ProfilePictureRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class FilePersistenceHelper {

    private static final int UPLOAD_URL_EXPIRY_MINUTES = 5;

    private final DebateFileMetadataRepository debateFileRepository;
    private final ProfilePictureRepository profilePictureRepository;
    private final OutboxHelper outboxHelper;
    private final DebateFileMapper debateFileMapper;

    @Transactional
    public DebateFileMetadata saveNewDebateFileMetadata(Integer debateId, Integer userId,
                                                        String fileName, String objectKey,
                                                        String contentType, long sizeBytes) {
        return debateFileRepository.save(DebateFileMetadata.builder()
                .debateId(debateId)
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
    public DebateFileMetadata findDebateFileForUpdate(Integer fileId) {
        return debateFileRepository.findByIdAndDeletedFalse(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));
    }

    @Transactional
    public void softDeleteDebateFileAndPublishEvent(DebateFileMetadata metadata) {
        metadata.setDeleted(true);
        metadata.setStatus(FileStatus.DELETED);
        debateFileRepository.save(metadata);

        FileDeletedEvent event = debateFileMapper.toDeletedEvent(metadata);
        outboxHelper.saveOutbox(metadata.getId(), EventType.FILE_DELETED, event);
    }

    @Transactional(readOnly = true)
    public List<DebateFileMetadata> findCompletedDebateFiles(Integer debateId) {
        return debateFileRepository.findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(debateId, FileStatus.COMPLETED);
    }

    @Transactional
    public void confirmDebateFileAndPublish(DebateFileMetadata metadata) {
        metadata.setStatus(FileStatus.COMPLETED);
        debateFileRepository.save(metadata);

        FileUploadedEvent event = debateFileMapper.toUploadedEvent(metadata);
        outboxHelper.saveOutbox(metadata.getId(), EventType.FILE_UPLOADED, event);
    }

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
    public void confirmProfilePictureStatus(ProfilePictureMetadata metadata) {
        metadata.setStatus(FileStatus.COMPLETED);
        profilePictureRepository.save(metadata);
    }

    @Transactional
    public void markDebateFileAsFailed(Integer id) {
        debateFileRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            m.setStatus(FileStatus.FAILED);
            debateFileRepository.save(m);
        });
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
    public void softDeleteDebateFileById(Integer id) {
        debateFileRepository.findById(id).ifPresent(m -> {
            m.setDeleted(true);
            debateFileRepository.save(m);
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
