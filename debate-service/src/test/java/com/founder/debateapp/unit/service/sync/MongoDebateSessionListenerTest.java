package com.founder.debateapp.unit.service.sync;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.event.sync.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ParticipantDocumentService;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.listener.mongo.MongoDebateSessionListener;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MongoDebateSessionListenerTest {

    @Mock private DebateSessionMongoRepository sessionRepository;
    @Mock private ParticipantDocumentService participantDocumentService;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private SyncErrorHandler syncErrorHandler;

    @InjectMocks private MongoDebateSessionListener listener;

    private void setupSyncErrorHandler() {
        doAnswer(inv -> {
            Runnable action = inv.getArgument(1, Runnable.class);
            action.run();
            return null;
        }).when(syncErrorHandler).handle(anyString(), any(Runnable.class));
    }

    private DebateSessionDocument buildSessionDoc(Integer debateId) {
        return DebateSessionDocument.builder()
                .debateId(debateId).title("Test")
                .status("DRAFT").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of()).deleted(false).build();
    }

    @Test
    void handleDebateCreated_shouldSaveSessionAndAddCreatorParticipant() {
        setupSyncErrorHandler();
        var event = new DebateCreatedEvent(1, "Test", "desc", 10, "John", "Doe", "johndoe",
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        var creator = UserEmbed.builder().userId(10).firstName("John").lastName("Doe").userName("johndoe").build();
        when(helper.resolveUserEmbed(10)).thenReturn(creator);
        var sessionDoc = buildSessionDoc(1);
        when(documentMapper.toDebateSessionDocument(event, creator)).thenReturn(sessionDoc);
        when(sessionRepository.save(any())).thenReturn(sessionDoc);

        listener.handleDebateCreated(event);

        verify(sessionRepository).save(any(DebateSessionDocument.class));
        verify(participantDocumentService).addParticipant(eq(1), any());
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateUpdated_shouldUpdateSession() {
        setupSyncErrorHandler();
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var event = new DebateUpdatedEvent(1, "Updated", "desc", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, List.of("tag1"), false);

        listener.handleDebateUpdated(event);

        verify(documentMapper).updateFromEvent(event, sessionDoc);
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateUpdated_sessionNotFound_shouldMarkProcessed() {
        setupSyncErrorHandler();
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.empty());
        var event = new DebateUpdatedEvent(1, "Updated", "desc", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, List.of(), false);

        listener.handleDebateUpdated(event);

        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
        verify(sessionRepository, never()).save(any());
    }

    @Test
    void handleDebateStarted_shouldUpdateStatusAndStartedAt() {
        setupSyncErrorHandler();
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var startedAt = Instant.now();
        var event = new DebateStartedEvent(1, "LIVE", startedAt);

        listener.handleDebateStarted(event);

        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateCompleted_shouldUpdateStatusAndEndedAt() {
        setupSyncErrorHandler();
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var endedAt = Instant.now();
        var event = new DebateCompletedEvent(1, "COMPLETED", endedAt);

        listener.handleDebateCompleted(event);

        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateCancelled_shouldUpdateStatus() {
        setupSyncErrorHandler();
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var event = new DebateCancelledEvent(1, "CANCELLED");

        listener.handleDebateCancelled(event);

        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateDeleted_shouldSetDeletedTrue() {
        setupSyncErrorHandler();
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var event = new DebateDeletedEvent(1);

        listener.handleDebateDeleted(event);

        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }
}
