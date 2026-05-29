package com.founder.fileservice.service;

import com.founder.fileservice.client.DebateClient;
import com.founder.fileservice.dto.response.DebateFileResponse;
import com.founder.fileservice.dto.response.ParticipantResponse;
import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.exception.error.ParticipantCheckException;
import com.founder.fileservice.mapper.DebateFileMapper;
import com.founder.fileservice.repository.DebateFileMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateFileService {

    private final DebateFileMetadataRepository repository;
    private final FilePersistenceHelper persistenceHelper;
    private final S3Service s3Service;
    private final FileValidator fileValidator;
    private final DebateClient debateClient;
    private final DebateFileMapper debateFileMapper;

    public DebateFileResponse requestDebateFileUploadUrl(Integer debateId, Integer userId,
                                                         String fileName, String contentType, long sizeBytes) {
        var participant = debateClient.getParticipant(debateId, userId);
        if (!canUploadFile(participant)) {
            throw new ParticipantCheckException(debateId, userId);
        }

        String extension = fileValidator.preValidate(fileName, contentType, sizeBytes);
        String objectKey = "debates/" + debateId + "/files/" + UUID.randomUUID() + "." + extension;

        DebateFileMetadata metadata = persistenceHelper.saveNewDebateFileMetadata(debateId, userId, fileName, objectKey, contentType, sizeBytes);

        String uploadUrl = s3Service.generatePresignedUploadUrl(objectKey, contentType, sizeBytes);

        log.info("Presigned upload URL generated: fileId={}, debateId={}, userId={}",
                metadata.getId(), debateId, userId);

        return debateFileMapper.toResponseWithUploadUrl(metadata, uploadUrl);
    }

    public void delete(Integer fileId, Integer userId) {
        DebateFileMetadata metadata = persistenceHelper.findDebateFileForUpdate(fileId);

        if (!metadata.getUserId().equals(userId)) {
            throw new FileOwnershipException(fileId, userId);
        }

        String objectKey = metadata.getObjectKey();
        persistenceHelper.softDeleteDebateFileAndPublishEvent(metadata);

        s3Service.deleteFile(objectKey);

        log.info("File deleted: fileId={}, userId={}", fileId, userId);
    }

    public List<DebateFileResponse> listDebateFiles(Integer debateId, Integer userId) {
        var participant = debateClient.getParticipant(debateId, userId);
        if (!canAccessFile(participant)) {
            throw new ParticipantCheckException(debateId, userId);
        }

        List<DebateFileMetadata> files = persistenceHelper.findCompletedDebateFiles(debateId);

        return files.stream()
                .map(this::toResponseWithUrl)
                .toList();
    }

    public DebateFileResponse confirmDebateFile(Integer fileId, Integer userId) {
        DebateFileMetadata metadata = persistenceHelper.findDebateFileForUpdate(fileId);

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

        if (metadata.getStatus() != FileStatus.COMPLETED) {
            throw new FileNotFoundException(metadata.getId());
        }

        return toResponseWithUrl(metadata);
    }

    private void confirmPending(DebateFileMetadata metadata) {
        try {
            s3Service.headObject(metadata.getObjectKey());
        } catch (NoSuchKeyException e) {
            log.warn("File not found in S3 during confirm: fileId={}, objectKey={}", metadata.getId(), metadata.getObjectKey());
            throw new FileNotFoundException(metadata.getId());
        }

        persistenceHelper.confirmDebateFileAndPublish(metadata);

        log.info("File confirmed via lazy confirm: fileId={}", metadata.getId());
    }

    private DebateFileResponse toResponseWithUrl(DebateFileMetadata metadata) {
        String downloadUrl = s3Service.generatePresignedDownloadUrl(metadata.getObjectKey());
        return debateFileMapper.toResponseWithDownloadUrl(metadata, downloadUrl);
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
