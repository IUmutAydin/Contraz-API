package com.founder.fileservice.unit.service.file;

import com.founder.fileservice.entity.outbox.EventType;
import com.founder.fileservice.event.profile.ProfilePictureUploadedEvent;
import com.founder.fileservice.kafka.outbox.OutboxHelper;
import com.founder.fileservice.repository.profile.ProfilePictureRepository;
import com.founder.fileservice.service.FilePersistenceHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
    private static final ProfilePictureUploadedEvent event = new ProfilePictureUploadedEvent(USER_ID, "http://url", "key");

    @Test
    void confirmProfilePictureAndPublish_pendingFile_publishesEventAndReturnsTrue() {
        when(profilePictureRepository.updateStatusToCompletedIfPending(FILE_ID)).thenReturn(1);

        boolean result = persistenceHelper.confirmProfilePictureAndPublish(FILE_ID, event);

        assertThat(result).isTrue();
        verify(outboxHelper).saveOutbox(eq(String.valueOf(event.userId())), eq("profile-picture"),
                eq(EventType.PROFILE_PICTURE_UPLOADED), eq(event));
    }

    @Test
    void confirmProfilePictureAndPublish_alreadyCompleted_returnsFalseNoEvent() {
        when(profilePictureRepository.updateStatusToCompletedIfPending(FILE_ID)).thenReturn(0);

        boolean result = persistenceHelper.confirmProfilePictureAndPublish(FILE_ID, event);

        assertThat(result).isFalse();
        verify(outboxHelper, never()).saveOutbox(anyString(), anyString(), any(), any());
    }
}
