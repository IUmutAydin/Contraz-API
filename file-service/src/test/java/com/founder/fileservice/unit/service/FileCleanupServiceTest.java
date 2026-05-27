package com.founder.fileservice.unit.service;

import com.founder.fileservice.entity.DebateFileMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.ProfilePictureMetadata;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.repository.DebateFileMetadataRepository;
import com.founder.fileservice.repository.ProfilePictureRepository;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.S3Service;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileCleanupServiceTest {

    @Mock private DebateFileMetadataRepository debateFileRepository;
    @Mock private ProfilePictureRepository profilePictureRepository;
    @Mock private S3Service s3Service;
    @Mock private S3Properties s3Properties;

    @InjectMocks private FileCleanupService fileCleanupService;

    private static final int BATCH_SIZE = 100;

    private DebateFileMetadata buildExpiredDebateFile() {
        return DebateFileMetadata.builder()
                .id(1)
                .debateId(10)
                .userId(100)
                .originalName("test.pdf")
                .objectKey("debates/10/files/uuid.pdf")
                .contentType("application/pdf")
                .sizeBytes(1024L)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().minusSeconds(600))
                .build();
    }

    private DebateFileMetadata buildFailedDebateFile() {
        return DebateFileMetadata.builder()
                .id(3)
                .debateId(10)
                .userId(100)
                .originalName("failed.pdf")
                .objectKey("debates/10/files/failed-uuid.pdf")
                .contentType("application/pdf")
                .sizeBytes(512L)
                .status(FileStatus.FAILED)
                .build();
    }

    private ProfilePictureMetadata buildExpiredProfilePicture() {
        return ProfilePictureMetadata.builder()
                .id(2)
                .userId(100)
                .originalName("avatar.png")
                .objectKey("100/uuid.png")
                .contentType("image/png")
                .sizeBytes(2048L)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().minusSeconds(600))
                .build();
    }

    private ProfilePictureMetadata buildFailedProfilePicture() {
        return ProfilePictureMetadata.builder()
                .id(4)
                .userId(100)
                .originalName("failed-avatar.png")
                .objectKey("100/failed-uuid.png")
                .contentType("image/png")
                .sizeBytes(1024L)
                .status(FileStatus.FAILED)
                .build();
    }

    @BeforeEach
    void setUp() {
        S3Properties.Cleanup cleanup = new S3Properties.Cleanup(BATCH_SIZE, 300000, 600000);
        when(s3Properties.cleanup()).thenReturn(cleanup);
    }

    @Test
    void cleanupExpiredPendingFiles_withExpiredDebateFiles_deletesFromS3AndMarksDeleted() {
        var file1 = buildExpiredDebateFile();
        var file2 = DebateFileMetadata.builder()
                .id(5).debateId(11).userId(101)
                .originalName("doc.pdf")
                .objectKey("debates/11/files/uuid2.pdf")
                .contentType("application/pdf").sizeBytes(2048L)
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().minusSeconds(300))
                .build();
        when(debateFileRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(file1, file2));
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(s3Service).deleteFile("debates/10/files/uuid.pdf");
        verify(s3Service).deleteFile("debates/11/files/uuid2.pdf");
        verify(debateFileRepository, times(2)).save(argThat(metadata ->
                metadata.isDeleted() && metadata.getStatus() == FileStatus.FAILED
        ));
    }

    @Test
    void cleanupExpiredPendingFiles_withExpiredProfilePictures_deletesFromS3AndMarksDeleted() {
        var picture = buildExpiredProfilePicture();
        when(debateFileRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(picture));

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(s3Service).deleteProfilesFile("100/uuid.png");
        verify(profilePictureRepository).save(argThat(metadata ->
                metadata.isDeleted() && metadata.getStatus() == FileStatus.FAILED
        ));
    }

    @Test
    void cleanupExpiredPendingFiles_withNoExpiredFiles_doesNothing() {
        when(debateFileRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(s3Service, never()).deleteFile(anyString());
        verify(s3Service, never()).deleteProfilesFile(anyString());
        verify(debateFileRepository, never()).save(any());
        verify(profilePictureRepository, never()).save(any());
    }

    @Test
    void cleanupExpiredPendingFiles_s3DeleteFails_stillMarksMetadataDeleted() {
        var file = buildExpiredDebateFile();
        when(debateFileRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(file));
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        doThrow(new RuntimeException("S3 unavailable")).when(s3Service).deleteFile(anyString());

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(debateFileRepository).save(argThat(metadata ->
                metadata.isDeleted() && metadata.getStatus() == FileStatus.FAILED
        ));
    }

    @Test
    void cleanupExpiredPendingFiles_usesBatchSizeFromConfig() {
        when(debateFileRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupExpiredPendingFiles();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(debateFileRepository).findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(BATCH_SIZE);
    }

    @Test
    void cleanupFailedFiles_withFailedDebateFiles_deletesFromS3AndMarksDeleted() {
        var failedFile = buildFailedDebateFile();
        when(debateFileRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(List.of(failedFile));
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service).deleteFile("debates/10/files/failed-uuid.pdf");
        verify(debateFileRepository).save(argThat(metadata ->
                metadata.isDeleted()
        ));
        verify(debateFileRepository).save(argThat(metadata ->
                metadata.getStatus() == FileStatus.FAILED
        ));
    }

    @Test
    void cleanupFailedFiles_withFailedProfilePictures_deletesFromS3AndMarksDeleted() {
        var failedPicture = buildFailedProfilePicture();
        when(debateFileRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(List.of(failedPicture));

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service).deleteProfilesFile("100/failed-uuid.png");
        verify(profilePictureRepository).save(argThat(ProfilePictureMetadata::isDeleted));
    }

    @Test
    void cleanupFailedFiles_withNoFailedFiles_doesNothing() {
        when(debateFileRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service, never()).deleteFile(anyString());
        verify(s3Service, never()).deleteProfilesFile(anyString());
        verify(debateFileRepository, never()).save(any());
        verify(profilePictureRepository, never()).save(any());
    }

    @Test
    void cleanupFailedFiles_s3DeleteFails_stillMarksMetadataDeleted() {
        var failedFile = buildFailedDebateFile();
        when(debateFileRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(List.of(failedFile));
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        doThrow(new RuntimeException("S3 unavailable")).when(s3Service).deleteFile(anyString());

        fileCleanupService.cleanupFailedFiles();

        verify(debateFileRepository).save(argThat(metadata ->
                metadata.isDeleted()
        ));
    }
}
