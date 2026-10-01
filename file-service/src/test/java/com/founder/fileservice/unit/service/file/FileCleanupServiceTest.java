package com.founder.fileservice.unit.service.file;

import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.properties.S3Properties;
import com.founder.fileservice.repository.club.ClubBannerRepository;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.service.FileCleanupService;
import com.founder.fileservice.service.FilePersistenceHelper;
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

    @Mock private ProfilePictureRepository profilePictureRepository;
    @Mock private ClubBannerRepository clubBannerRepository;
    @Mock private FilePersistenceHelper persistenceHelper;
    @Mock private S3Service s3Service;
    @Mock private S3Properties s3Properties;

    @InjectMocks private FileCleanupService fileCleanupService;

    private static final int BATCH_SIZE = 100;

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
        lenient().when(s3Properties.cleanup()).thenReturn(cleanup);
        lenient().when(clubBannerRepository.findExpiredByStatus(
                eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());
        lenient().when(clubBannerRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());
    }

    @Test
    void cleanupExpiredPendingFiles_withExpiredProfilePictures_deletesFromS3AndMarksFailed() {
        var picture = buildExpiredProfilePicture();
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(picture));

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(s3Service).deleteFile("100/uuid.png");
        verify(persistenceHelper).markProfilePictureAsFailed(2);
    }

    @Test
    void cleanupExpiredPendingFiles_withNoExpiredFiles_doesNothing() {
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(s3Service, never()).deleteFile(anyString());
        verify(persistenceHelper, never()).markProfilePictureAsFailed(anyInt());
    }

    @Test
    void cleanupExpiredPendingFiles_s3DeleteFails_stillMarksMetadataFailed() {
        var picture = buildExpiredProfilePicture();
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(picture));
        doThrow(new RuntimeException("S3 unavailable")).when(s3Service).deleteFile(anyString());

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(persistenceHelper).markProfilePictureAsFailed(2);
    }

    @Test
    void cleanupExpiredPendingFiles_usesBatchSizeFromConfig() {
        when(profilePictureRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupExpiredPendingFiles();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(profilePictureRepository).findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(BATCH_SIZE);
    }

    @Test
    void cleanupFailedFiles_withFailedProfilePictures_deletesFromS3AndSoftDeletes() {
        var failedPicture = buildFailedProfilePicture();
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(List.of(failedPicture));

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service).deleteFile("100/failed-uuid.png");
        verify(persistenceHelper).softDeleteProfilePictureById(4);
    }

    @Test
    void cleanupFailedFiles_withNoFailedFiles_doesNothing() {
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(Collections.emptyList());

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service, never()).deleteFile(anyString());
        verify(persistenceHelper, never()).softDeleteProfilePictureById(anyInt());
    }

    @Test
    void cleanupFailedFiles_s3DeleteFails_stillSoftDeletes() {
        var failedPicture = buildFailedProfilePicture();
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(List.of(failedPicture));
        doThrow(new RuntimeException("S3 unavailable")).when(s3Service).deleteFile(anyString());

        fileCleanupService.cleanupFailedFiles();

        verify(persistenceHelper).softDeleteProfilePictureById(4);
    }

    @Test
    void cleanupFailedFiles_withPreviouslyPublishedProfilePicture_preservesS3ObjectAndSoftDeletesMetadata() {
        var failedPicture = buildFailedProfilePicture();
        failedPicture.setUpdatedAt(Instant.parse("2026-08-31T10:30:00Z"));
        when(profilePictureRepository.findAllFailed(any(Pageable.class)))
                .thenReturn(List.of(failedPicture));

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service, never()).deleteFile(failedPicture.getObjectKey());
        verify(persistenceHelper).softDeleteProfilePictureById(failedPicture.getId());
    }

    @Test
    void cleanupProfilePicturesByUserId_withPictures_deletesFromS3AndSoftDeletes() {
        var picture1 = ProfilePictureMetadata.builder().id(10).userId(100).objectKey("100/uuid1.png").status(FileStatus.COMPLETED).build();
        var picture2 = ProfilePictureMetadata.builder().id(11).userId(100).objectKey("100/uuid2.png").status(FileStatus.COMPLETED).build();
        when(profilePictureRepository.findAllByUserIdAndDeletedFalse(100))
                .thenReturn(List.of(picture1, picture2));

        fileCleanupService.cleanupProfilePicturesByUserId(100);

        verify(s3Service).deleteFile("100/uuid1.png");
        verify(s3Service).deleteFile("100/uuid2.png");
        verify(persistenceHelper).softDeleteProfilePictureById(10);
        verify(persistenceHelper).softDeleteProfilePictureById(11);
        verify(persistenceHelper).deleteUserOwnedData(100);
    }

    @Test
    void cleanupProfilePicturesByUserId_noPictures_doesNothing() {
        when(profilePictureRepository.findAllByUserIdAndDeletedFalse(100))
                .thenReturn(List.of());

        fileCleanupService.cleanupProfilePicturesByUserId(100);

        verify(s3Service, never()).deleteFile(anyString());
        verify(persistenceHelper, never()).softDeleteProfilePictureById(anyInt());
        verify(persistenceHelper).deleteUserOwnedData(100);
    }

    @Test
    void cleanupProfilePicturesByUserId_s3DeleteFails_stillSoftDeletes() {
        var picture = ProfilePictureMetadata.builder().id(10).userId(100).objectKey("100/uuid1.png").status(FileStatus.COMPLETED).build();
        when(profilePictureRepository.findAllByUserIdAndDeletedFalse(100))
                .thenReturn(List.of(picture));
        doThrow(new RuntimeException("S3 down")).when(s3Service).deleteFile(anyString());

        fileCleanupService.cleanupProfilePicturesByUserId(100);

        verify(persistenceHelper).softDeleteProfilePictureById(10);
        verify(persistenceHelper).deleteUserOwnedData(100);
    }

    @Test
    void cleanupExpiredPendingFiles_withExpiredClubBanners_deletesFromS3AndMarksFailed() {
        var banner = ClubBannerMetadata.builder()
                .id(20)
                .clubId(7)
                .uploadedByUserId(1)
                .objectKey("clubs/7/expired.png")
                .status(FileStatus.PENDING)
                .expiresAt(Instant.now().minusSeconds(600))
                .build();
        when(clubBannerRepository.findExpiredByStatus(eq(FileStatus.PENDING), any(Instant.class), any(Pageable.class)))
                .thenReturn(List.of(banner));

        fileCleanupService.cleanupExpiredPendingFiles();

        verify(s3Service).deleteFile("clubs/7/expired.png");
        verify(persistenceHelper).markClubBannerAsFailed(20);
    }

    @Test
    void cleanupFailedFiles_withFailedClubBanners_deletesFromS3AndSoftDeletes() {
        var banner = ClubBannerMetadata.builder()
                .id(21)
                .clubId(7)
                .uploadedByUserId(1)
                .objectKey("clubs/7/failed.png")
                .status(FileStatus.FAILED)
                .build();
        when(clubBannerRepository.findAllFailed(any(Pageable.class))).thenReturn(List.of(banner));

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service).deleteFile("clubs/7/failed.png");
        verify(persistenceHelper).softDeleteClubBannerById(21);
    }

    @Test
    void cleanupFailedFiles_withPreviouslyPublishedClubBanner_preservesS3ObjectAndSoftDeletesMetadata() {
        var banner = ClubBannerMetadata.builder()
                .id(21)
                .clubId(7)
                .uploadedByUserId(1)
                .objectKey("clubs/7/banner")
                .status(FileStatus.FAILED)
                .build();
        banner.setUpdatedAt(Instant.parse("2026-08-31T10:30:00Z"));
        when(clubBannerRepository.findAllFailed(any(Pageable.class))).thenReturn(List.of(banner));

        fileCleanupService.cleanupFailedFiles();

        verify(s3Service, never()).deleteFile(banner.getObjectKey());
        verify(persistenceHelper).softDeleteClubBannerById(banner.getId());
    }

    @Test
    void cleanupClubBannersByClubId_deletesEveryActiveBanner() {
        var first = ClubBannerMetadata.builder()
                .id(24)
                .clubId(7)
                .objectKey("clubs/7/first.png")
                .status(FileStatus.COMPLETED)
                .build();
        var second = ClubBannerMetadata.builder()
                .id(25)
                .clubId(7)
                .objectKey("clubs/7/second.png")
                .status(FileStatus.COMPLETED)
                .build();
        when(clubBannerRepository.findAllByClubIdAndDeletedFalse(7)).thenReturn(List.of(first, second));

        fileCleanupService.cleanupClubBannersByClubId(7);

        verify(s3Service).deleteFile("clubs/7/first.png");
        verify(s3Service).deleteFile("clubs/7/second.png");
        verify(persistenceHelper).softDeleteClubBannerById(24);
        verify(persistenceHelper).softDeleteClubBannerById(25);
    }
}
