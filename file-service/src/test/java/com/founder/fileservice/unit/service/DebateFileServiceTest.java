package com.founder.fileservice.unit.service;

import com.founder.fileservice.client.DebateClient;
import com.founder.fileservice.dto.response.DebateFileResponse;
import com.founder.fileservice.dto.response.ParticipantResponse;
import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.FileDeletedEvent;
import com.founder.fileservice.event.FileUploadedEvent;
import com.founder.fileservice.exception.error.FileNotFoundException;
import com.founder.fileservice.exception.error.FileOwnershipException;
import com.founder.fileservice.exception.error.ParticipantCheckException;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.mapper.DebateFileMapper;
import com.founder.fileservice.repository.DebateFileMetadataRepository;
import com.founder.fileservice.service.DebateFileService;
import com.founder.fileservice.service.FileValidator;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateFileServiceTest {

    @Mock private DebateFileMetadataRepository repository;
    @Mock private OutboxHelper outboxHelper;
    @Mock private S3Service s3Service;
    @Mock private FileValidator fileValidator;
    @Mock private DebateClient debateClient;
    @Mock private DebateFileMapper debateFileMapper;

    @InjectMocks private DebateFileService debateFileService;

    private static final Integer DEBATE_ID = 1;
    private static final Integer USER_ID = 1;
    private static final Integer FILE_ID = 1;
    private static final String FILE_NAME = "test.png";
    private static final String CONTENT_TYPE = "image/png";
    private static final long SIZE_BYTES = 1024L;

    private ParticipantResponse buildParticipant(String role, String status, String side) {
        return ParticipantResponse.builder()
                .id(1)
                .role(role)
                .status(status)
                .side(side)
                .user(ParticipantResponse.UserInfo.builder().userId(USER_ID).build())
                .build();
    }

    private DebateFileMetadata buildPendingMetadata() {
        return DebateFileMetadata.builder()
                .id(FILE_ID)
                .debateId(DEBATE_ID)
                .userId(USER_ID)
                .originalName(FILE_NAME)
                .objectKey("debates/1/files/uuid.png")
                .contentType(CONTENT_TYPE)
                .sizeBytes(SIZE_BYTES)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    private DebateFileMetadata buildCompletedMetadata() {
        return DebateFileMetadata.builder()
                .id(FILE_ID)
                .debateId(DEBATE_ID)
                .userId(USER_ID)
                .originalName(FILE_NAME)
                .objectKey("debates/1/files/uuid.png")
                .contentType(CONTENT_TYPE)
                .sizeBytes(SIZE_BYTES)
                .status(FileStatus.COMPLETED)
                .expiresAt(Instant.now().plusSeconds(300))
                .build();
    }

    @Test
    void requestDebateFileUploadUrl_validRequest_returnsUploadUrl() {
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(fileValidator.preValidate(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(repository.save(any(DebateFileMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, DebateFileMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://upload-url");
        when(debateFileMapper.toResponseWithUploadUrl(any(DebateFileMetadata.class), eq("http://upload-url")))
                .thenReturn(DebateFileResponse.builder()
                        .id(FILE_ID).debateId(DEBATE_ID).userId(USER_ID)
                        .uploadUrl("http://upload-url").status("PENDING").build());

        var result = debateFileService.requestDebateFileUploadUrl(DEBATE_ID, USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        assertThat(result.uploadUrl()).isEqualTo("http://upload-url");
        assertThat(result.id()).isEqualTo(FILE_ID);
        verify(repository).save(argThat(m ->
                m.getDebateId().equals(DEBATE_ID) &&
                m.getUserId().equals(USER_ID) &&
                m.getStatus() == FileStatus.PENDING
        ));
    }

    @Test
    void requestDebateFileUploadUrl_creatorRole_returnsUploadUrl() {
        var participant = buildParticipant("CREATOR", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(fileValidator.preValidate(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(repository.save(any(DebateFileMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, DebateFileMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://upload-url");
        when(debateFileMapper.toResponseWithUploadUrl(any(DebateFileMetadata.class), eq("http://upload-url")))
                .thenReturn(DebateFileResponse.builder().id(FILE_ID).uploadUrl("http://upload-url").build());

        var result = debateFileService.requestDebateFileUploadUrl(DEBATE_ID, USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        assertThat(result).isNotNull();
    }

    @Test
    void requestDebateFileUploadUrl_moderatorRole_returnsUploadUrl() {
        var participant = buildParticipant("MODERATOR", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(fileValidator.preValidate(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(repository.save(any(DebateFileMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, DebateFileMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://upload-url");
        when(debateFileMapper.toResponseWithUploadUrl(any(DebateFileMetadata.class), eq("http://upload-url")))
                .thenReturn(DebateFileResponse.builder().id(FILE_ID).uploadUrl("http://upload-url").build());

        var result = debateFileService.requestDebateFileUploadUrl(DEBATE_ID, USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        assertThat(result).isNotNull();
    }

    @Test
    void requestDebateFileUploadUrl_acceptedObserver_throwsParticipantCheck() {
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "OBSERVER");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);

        assertThatThrownBy(() -> debateFileService.requestDebateFileUploadUrl(DEBATE_ID, USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES))
                .isInstanceOf(ParticipantCheckException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void requestDebateFileUploadUrl_nullParticipant_throwsParticipantCheck() {
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(null);

        assertThatThrownBy(() -> debateFileService.requestDebateFileUploadUrl(DEBATE_ID, USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES))
                .isInstanceOf(ParticipantCheckException.class);
    }

    @Test
    void requestDebateFileUploadUrl_validatesFile() {
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(fileValidator.preValidate(FILE_NAME, CONTENT_TYPE, SIZE_BYTES)).thenReturn("png");
        when(repository.save(any(DebateFileMetadata.class))).thenAnswer(inv -> {
            var m = inv.getArgument(0, DebateFileMetadata.class);
            ReflectionTestUtils.setField(m, "id", FILE_ID);
            return m;
        });
        when(s3Service.generatePresignedUploadUrl(anyString(), eq(CONTENT_TYPE), eq(SIZE_BYTES)))
                .thenReturn("http://upload-url");
        when(debateFileMapper.toResponseWithUploadUrl(any(DebateFileMetadata.class), anyString()))
                .thenReturn(DebateFileResponse.builder().id(FILE_ID).build());

        debateFileService.requestDebateFileUploadUrl(DEBATE_ID, USER_ID, FILE_NAME, CONTENT_TYPE, SIZE_BYTES);

        verify(fileValidator).preValidate(FILE_NAME, CONTENT_TYPE, SIZE_BYTES);
    }

    @Test
    void confirmDebateFile_pendingFile_completesAndPublishesEvent() {
        var metadata = buildPendingMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(s3Service.headObject(metadata.getObjectKey())).thenReturn(mock(HeadObjectResponse.class));
        when(repository.save(any(DebateFileMetadata.class))).thenAnswer(inv -> inv.getArgument(0, DebateFileMetadata.class));
        var uploadedEvent = FileUploadedEvent.builder().fileId(FILE_ID).build();
        when(debateFileMapper.toUploadedEvent(any(DebateFileMetadata.class))).thenReturn(uploadedEvent);
        when(s3Service.generatePresignedDownloadUrl(metadata.getObjectKey())).thenReturn("http://download-url");
        when(debateFileMapper.toResponseWithDownloadUrl(any(DebateFileMetadata.class), eq("http://download-url")))
                .thenReturn(DebateFileResponse.builder().id(FILE_ID).downloadUrl("http://download-url").status("COMPLETED").build());

        var result = debateFileService.confirmDebateFile(FILE_ID, USER_ID);

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.downloadUrl()).isEqualTo("http://download-url");
        verify(outboxHelper).saveOutbox(eq(FILE_ID), eq(EventType.FILE_UPLOADED), eq(uploadedEvent));
    }

    @Test
    void confirmDebateFile_alreadyCompleted_returnsDownloadUrl() {
        var metadata = buildCompletedMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(s3Service.generatePresignedDownloadUrl(metadata.getObjectKey())).thenReturn("http://download-url");
        when(debateFileMapper.toResponseWithDownloadUrl(metadata, "http://download-url"))
                .thenReturn(DebateFileResponse.builder().id(FILE_ID).downloadUrl("http://download-url").status("COMPLETED").build());

        var result = debateFileService.confirmDebateFile(FILE_ID, USER_ID);

        assertThat(result.downloadUrl()).isEqualTo("http://download-url");
        verify(s3Service, never()).headObject(anyString());
        verify(outboxHelper, never()).saveOutbox(anyInt(), any(), any());
    }

    @Test
    void confirmDebateFile_s3NotFound_throwsAndStatusRemainsPending() {
        var metadata = buildPendingMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(s3Service.headObject(metadata.getObjectKey())).thenThrow(NoSuchKeyException.builder().build());

        assertThatThrownBy(() -> debateFileService.confirmDebateFile(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);

        verify(repository, never()).save(any(DebateFileMetadata.class));
    }

    @Test
    void confirmDebateFile_notParticipant_throwsParticipantCheck() {
        var metadata = buildPendingMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(null);

        assertThatThrownBy(() -> debateFileService.confirmDebateFile(FILE_ID, USER_ID))
                .isInstanceOf(ParticipantCheckException.class);
    }

    @Test
    void confirmDebateFile_notFound_throwsFileNotFoundException() {
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> debateFileService.confirmDebateFile(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void delete_owner_succeeds() {
        var metadata = buildCompletedMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));
        when(repository.save(any(DebateFileMetadata.class))).thenAnswer(inv -> inv.getArgument(0, DebateFileMetadata.class));
        var deletedEvent = FileDeletedEvent.builder().fileId(FILE_ID).build();
        when(debateFileMapper.toDeletedEvent(any(DebateFileMetadata.class))).thenReturn(deletedEvent);

        debateFileService.delete(FILE_ID, USER_ID);

        verify(repository).save(argThat(m ->
                m.isDeleted() && m.getStatus() == FileStatus.DELETED
        ));
        verify(outboxHelper).saveOutbox(eq(FILE_ID), eq(EventType.FILE_DELETED), eq(deletedEvent));
        verify(s3Service).deleteFile(metadata.getObjectKey());
    }

    @Test
    void delete_notOwner_throwsFileOwnership() {
        var metadata = buildCompletedMetadata();
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.of(metadata));

        assertThatThrownBy(() -> debateFileService.delete(FILE_ID, 999))
                .isInstanceOf(FileOwnershipException.class);

        verify(repository, never()).save(any());
        verify(s3Service, never()).deleteFile(anyString());
    }

    @Test
    void delete_notFound_throwsFileNotFoundException() {
        when(repository.findByIdAndDeletedFalseForUpdate(FILE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> debateFileService.delete(FILE_ID, USER_ID))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void listDebateFiles_validParticipant_returnsCompletedFiles() {
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        var metadata1 = buildCompletedMetadata();
        ReflectionTestUtils.setField(metadata1, "id", 1);
        var metadata2 = buildCompletedMetadata();
        ReflectionTestUtils.setField(metadata2, "id", 2);
        when(repository.findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(DEBATE_ID, FileStatus.COMPLETED))
                .thenReturn(List.of(metadata1, metadata2));
        when(s3Service.generatePresignedDownloadUrl(anyString())).thenReturn("http://download-url");
        when(debateFileMapper.toResponseWithDownloadUrl(any(DebateFileMetadata.class), eq("http://download-url")))
                .thenAnswer(inv -> {
                    var m = inv.getArgument(0, DebateFileMetadata.class);
                    return DebateFileResponse.builder().id(m.getId()).downloadUrl("http://download-url").status("COMPLETED").build();
                });

        var result = debateFileService.listDebateFiles(DEBATE_ID, USER_ID);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).downloadUrl()).isEqualTo("http://download-url");
    }

    @Test
    void listDebateFiles_notParticipant_throwsParticipantCheck() {
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(null);

        assertThatThrownBy(() -> debateFileService.listDebateFiles(DEBATE_ID, USER_ID))
                .isInstanceOf(ParticipantCheckException.class);

        verify(repository, never()).findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(anyInt(), any());
    }

    @Test
    void listDebateFiles_excludesPendingFiles() {
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(repository.findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(DEBATE_ID, FileStatus.COMPLETED))
                .thenReturn(List.of());

        var result = debateFileService.listDebateFiles(DEBATE_ID, USER_ID);

        assertThat(result).isEmpty();
        verify(repository).findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(DEBATE_ID, FileStatus.COMPLETED);
    }

    @Test
    void listDebateFiles_excludesDeletedFiles() {
        var participant = buildParticipant("PARTICIPANT", "ACCEPTED", "PRO");
        when(debateClient.getParticipant(DEBATE_ID, USER_ID)).thenReturn(participant);
        when(repository.findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(DEBATE_ID, FileStatus.COMPLETED))
                .thenReturn(List.of());

        var result = debateFileService.listDebateFiles(DEBATE_ID, USER_ID);

        assertThat(result).isEmpty();
        verify(repository).findAllByDebateIdAndDeletedFalseAndStatusOrderByCreatedAtDesc(eq(DEBATE_ID), eq(FileStatus.COMPLETED));
    }
}
