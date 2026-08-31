package com.founder.fileservice.unit.service.club;

import com.founder.fileservice.entity.club.ClubBannerMetadata;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.club.ClubBannerDeletedEvent;
import com.founder.fileservice.event.club.ClubBannerUploadedEvent;
import com.founder.fileservice.exception.error.file.FileNotFoundException;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.club.ClubBannerRepository;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.service.FilePersistenceHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClubFilePersistenceHelperTest {

    @Mock
    private ProfilePictureRepository profilePictureRepository;

    @Mock
    private ClubBannerRepository clubBannerRepository;

    @Mock
    private OutboxHelper outboxHelper;

    @InjectMocks
    private FilePersistenceHelper persistenceHelper;

    @Test
    void saveNewClubBannerMetadata_setsPendingMetadata() {
        when(clubBannerRepository.save(any(ClubBannerMetadata.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var result = persistenceHelper.saveNewClubBannerMetadata(
                7, 1, "banner.png", "clubs/7/banner.png", "image/png", 4096L);

        assertThat(result.getClubId()).isEqualTo(7);
        assertThat(result.getUploadedByUserId()).isEqualTo(1);
        assertThat(result.getObjectKey()).isEqualTo("clubs/7/banner.png");
        assertThat(result.getStatus()).isEqualTo(FileStatus.PENDING);
        assertThat(result.getExpiresAt()).isNotNull();
    }

    @Test
    void findClubBanner_missingFile_throwsBannerNotFound() {
        when(clubBannerRepository.findByIdAndDeletedFalse(12)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> persistenceHelper.findClubBanner(12))
                .isInstanceOf(FileNotFoundException.class);
    }

    @Test
    void confirmClubBannerAndPublish_pendingFile_savesClubBannerEvent() {
        var event = new ClubBannerUploadedEvent(7, "http://banner-url");
        var updatedAt = java.time.Instant.parse("2026-08-31T10:30:00Z");
        when(clubBannerRepository.updateStatusToCompletedIfPending(12, updatedAt)).thenReturn(1);

        var result = persistenceHelper.confirmClubBannerAndPublish(12, event, updatedAt);

        assertThat(result).isTrue();
        verify(outboxHelper).saveOutbox("7", "club-banner", EventType.CLUB_BANNER_UPLOADED, event);
    }

    @Test
    void confirmClubBannerAndPublish_alreadyCompleted_doesNotPublishEvent() {
        var event = new ClubBannerUploadedEvent(7, "http://banner-url");
        var updatedAt = java.time.Instant.parse("2026-08-31T10:30:00Z");
        when(clubBannerRepository.updateStatusToCompletedIfPending(12, updatedAt)).thenReturn(0);

        var result = persistenceHelper.confirmClubBannerAndPublish(12, event, updatedAt);

        assertThat(result).isFalse();
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void markClubBannerAsFailed_updatesStatusWithoutSoftDeleting() {
        persistenceHelper.markClubBannerAsFailed(12);

        verify(clubBannerRepository).markAsFailed(12);
        verify(clubBannerRepository, never()).save(any(ClubBannerMetadata.class));
    }

    @Test
    void deleteClubBannerAndPublish_marksDeletedAndPublishesEvent() {
        var metadata = ClubBannerMetadata.builder()
                .id(12)
                .clubId(7)
                .uploadedByUserId(1)
                .objectKey("clubs/7/banner")
                .status(FileStatus.COMPLETED)
                .build();
        var event = new ClubBannerDeletedEvent(7);
        when(clubBannerRepository.findByIdAndDeletedFalse(12)).thenReturn(Optional.of(metadata));

        var result = persistenceHelper.deleteClubBannerAndPublish(12, event);

        assertThat(result).isTrue();
        assertThat(metadata.isDeleted()).isTrue();
        assertThat(metadata.getStatus()).isEqualTo(FileStatus.DELETED);
        verify(clubBannerRepository).save(metadata);
        verify(outboxHelper).saveOutbox("7", "club-banner", EventType.CLUB_BANNER_DELETED, event);
    }
}
