package com.founder.fileservice.unit.service.file;

import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.entity.FileStatus;
import com.founder.fileservice.entity.profile.ProfilePictureMetadata;
import com.founder.fileservice.event.profile.ProfilePictureDeletedEvent;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.service.FilePersistenceHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FilePersistenceHelperTest {

    @Mock private ProfilePictureRepository profilePictureRepository;
    @Mock private OutboxHelper outboxHelper;

    @InjectMocks private FilePersistenceHelper persistenceHelper;

    private static final Integer USER_ID = 1;
    private static final Integer FILE_ID = 1;
    private static final ProfilePictureUploadedEvent event = new ProfilePictureUploadedEvent(USER_ID, "http://url");

    @Test
    void confirmProfilePictureAndPublish_pendingFile_publishesEventAndReturnsTrue() {
        var updatedAt = Instant.parse("2026-08-31T10:30:00Z");
        when(profilePictureRepository.updateStatusToCompletedIfPending(FILE_ID, updatedAt)).thenReturn(1);

        boolean result = persistenceHelper.confirmProfilePictureAndPublish(FILE_ID, event, updatedAt);

        assertThat(result).isTrue();
        verify(outboxHelper).saveOutbox(eq(String.valueOf(event.userId())), eq("profile-picture"),
                eq(EventType.PROFILE_PICTURE_UPLOADED), eq(event));
    }

    @Test
    void confirmProfilePictureAndPublish_alreadyCompleted_returnsFalseNoEvent() {
        var updatedAt = Instant.parse("2026-08-31T10:30:00Z");
        when(profilePictureRepository.updateStatusToCompletedIfPending(FILE_ID, updatedAt)).thenReturn(0);

        boolean result = persistenceHelper.confirmProfilePictureAndPublish(FILE_ID, event, updatedAt);

        assertThat(result).isFalse();
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }

    @Test
    void markProfilePictureAsFailed_updatesStatusWithoutSoftDeleting() {
        persistenceHelper.markProfilePictureAsFailed(FILE_ID);

        verify(profilePictureRepository).markAsFailed(FILE_ID);
        verify(profilePictureRepository, never()).save(any(ProfilePictureMetadata.class));
    }

    @Test
    void saveNewProfilePictureMetadata_existingPicture_reusesRowAndObjectKey() {
        var existing = ProfilePictureMetadata.builder()
                .id(FILE_ID)
                .userId(USER_ID)
                .objectKey("1/legacy-picture.png")
                .status(FileStatus.COMPLETED)
                .build();
        when(profilePictureRepository.findFirstByUserIdAndDeletedFalseOrderByCreatedAtDesc(USER_ID))
                .thenReturn(Optional.of(existing));
        when(profilePictureRepository.save(existing)).thenReturn(existing);

        var result = persistenceHelper.saveNewProfilePictureMetadata(
                USER_ID, "avatar.png", "users/1/profile-picture", "image/png", 2048L);

        assertThat(result.getId()).isEqualTo(FILE_ID);
        assertThat(result.getObjectKey()).isEqualTo("1/legacy-picture.png");
        assertThat(result.getStatus()).isEqualTo(FileStatus.PENDING);
        assertThat(result.isDeleted()).isFalse();
    }

    @Test
    void deleteProfilePictureAndPublish_marksDeletedAndPublishesEvent() {
        var metadata = ProfilePictureMetadata.builder()
                .id(FILE_ID)
                .userId(USER_ID)
                .objectKey("users/1/profile-picture")
                .status(FileStatus.COMPLETED)
                .build();
        var event = new ProfilePictureDeletedEvent(USER_ID);
        when(profilePictureRepository.findByIdAndDeletedFalse(FILE_ID)).thenReturn(Optional.of(metadata));

        var result = persistenceHelper.deleteProfilePictureAndPublish(FILE_ID, event);

        assertThat(result).isTrue();
        assertThat(metadata.isDeleted()).isTrue();
        assertThat(metadata.getStatus()).isEqualTo(FileStatus.DELETED);
        verify(profilePictureRepository).save(metadata);
        verify(outboxHelper).saveOutbox("1", "profile-picture", EventType.PROFILE_PICTURE_DELETED, event);
    }
}
