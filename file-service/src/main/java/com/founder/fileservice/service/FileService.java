package com.founder.fileservice.service;

import com.founder.fileservice.client.DebateClient;
import com.founder.fileservice.dto.response.FileResponse;
import com.founder.fileservice.dto.response.ParticipantResponse;
import com.founder.fileservice.entity.FileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.exception.error.ParticipantCheckException;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.mapper.FileMapper;
import com.founder.fileservice.repository.FileMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class FileService {

    private final FileMetadataRepository repository;
    private final OutboxHelper outboxHelper;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final DebateClient debateClient;
    private final FileMapper fileMapper;

    private static final int UPLOAD_URL_EXPIRY_MINUTES = 5;

    
    @Transactional
    public FileResponse requestDebateFileUploadUrl(Integer debateId, Integer userId,
                                         String fileName, String contentType, long sizeBytes) {
        var participant = debateClient.getParticipant(debateId, userId);
        if (!canUploadFile(participant)) {
            throw new ParticipantCheckException(debateId, userId);
        }

        String extension = fileValidator.preValidate(fileName, contentType, sizeBytes);
        String objectKey = "debates/" + debateId + "/files/" + UUID.randomUUID() + "." + extension;

        FileMetadata metadata = repository.save(FileMetadata.builder()
                .debateId(debateId)
                .userId(userId)
                .originalName(fileName)
                .objectKey(objectKey)
                .contentType(contentType)
                .sizeBytes(sizeBytes)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().plus(Duration.ofMinutes(UPLOAD_URL_EXPIRY_MINUTES)))
                .build());

        String uploadUrl = s3Service.generatePresignedUploadUrl(objectKey, contentType, sizeBytes);

        log.info("Presigned upload URL generated: fileId={}, debateId={}, userId={}",
                metadata.getId(), debateId, userId);

        return fileMapper.toResponseWithUploadUrl(metadata, uploadUrl);
    }

    @Transactional
    public void delete(Integer fileId, Integer userId) {
        FileMetadata metadata = repository.findByIdAndDeletedFalseForUpdate(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));

        if (!metadata.getUserId().equals(userId)) {
            throw new FileOwnershipException(fileId, userId);
        }

        metadata.setDeleted(true);
        metadata.setStatus(FileStatus.DELETED);
        repository.save(metadata);

        FileDeletedEvent event = fileMapper.toDeletedEvent(metadata);
        outboxHelper.saveOutbox(metadata.getId(), EventType.FILE_DELETED, event);

        s3Service.deleteFile(metadata.getObjectKey());

        log.info("File deleted: fileId={}, userId={}", fileId, userId);
    }

    
    @Transactional(readOnly = true)
    public List<FileResponse> listDebateFiles(Integer debateId, Integer userId) {
        var participant = debateClient.getParticipant(debateId, userId);
        if (!canAccessFile(participant)) {
            throw new ParticipantCheckException(debateId, userId);
        }

        return repository.findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(debateId, FileStatus.COMPLETED)
                .stream()
                .map(this::toResponseWithUrl)
                .toList();
    }

    
    @Transactional
    public FileResponse confirmDebateFile(Integer fileId, Integer userId) {
        FileMetadata metadata = repository.findByIdAndDeletedFalseForUpdate(fileId)
                .orElseThrow(() -> new FileNotFoundException(fileId));

        var participant = debateClient.getParticipant(metadata.getDebateId(), userId);
        if (!canAccessFile(participant)) {
            throw new ParticipantCheckException(metadata.getDebateId(), userId);
        }

        if (metadata.getStatus() == FileStatus.COMPLETED) {
            return toResponseWithUrl(metadata);
        }

        if (metadata.getStatus() == FileStatus.PENDING) {
            confirmPending(metadata);
        }

        return toResponseWithUrl(metadata);
    }

    private void confirmPending(FileMetadata metadata) {
        try {
            s3Service.headObject(metadata.getObjectKey());

            metadata.setStatus(FileStatus.COMPLETED);
            repository.save(metadata);

            FileUploadedEvent event = fileMapper.toUploadedEvent(metadata);
            outboxHelper.saveOutbox(metadata.getId(), EventType.FILE_UPLOADED, event);

            log.info("File confirmed via lazy confirm: fileId={}", metadata.getId());
        } catch (NoSuchKeyException e) {
            log.warn("File not found in S3 during confirm: fileId={}, objectKey={}",
                    metadata.getId(), metadata.getObjectKey());
            throw new FileNotFoundException(metadata.getId());
        }
    }

    private FileResponse toResponseWithUrl(FileMetadata metadata) {
        String downloadUrl = s3Service.generatePresignedDownloadUrl(metadata.getObjectKey());
        return fileMapper.toResponseWithDownloadUrl(metadata, downloadUrl);
    }

    private boolean canUploadFile(ParticipantResponse participant) {
        if (participant == null) return false;
        if ("CREATOR".equals(participant.role()) || "MODERATOR".equals(participant.role())) return true;
        return "ACCEPTED".equals(participant.status()) && !"OBSERVER".equals(participant.side());
    }

    private boolean canAccessFile(ParticipantResponse participant) {
        if (participant == null) return false;
        if ("CREATOR".equals(participant.role()) || "MODERATOR".equals(participant.role())) return true;
        return "ACCEPTED".equals(participant.status());
    }
}
