package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.service.document.debate.ArgumentService;
import com.founder.debateapp.service.document.debate.ChatService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.listener.mongo.MongoDebateSessionListener;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MongoDebateSessionListenerTest {

    @Mock
    private DebateSessionMongoRepository sessionRepository;

    @Mock
    private OutboxHelper outboxHelper;

    @Mock
    private SyncErrorHandler errorHandler;

    @InjectMocks
    private MongoDebateSessionListener listener;

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @Mock
    private ArgumentService argumentService;

    @Mock
    private ChatService chatService;

    @BeforeEach
    void setUp() {
        lenient().doAnswer(inv -> {
            ((Runnable) inv.getArgument(1)).run();
            return null;
        }).when(errorHandler).handle(anyString(), any(Runnable.class));
    }

    @Test
    void handleDebateCreated_shouldSaveDocumentAndMarkProcessed() {
        // Given
        var event = new DebateCreatedEvent(1, "Title", "title", "desc", "topic",
                10, 100, "Ali", "Veli", "aliveli",
                "DRAFT", "FREE_FOR_ALL", "PUBLIC", "tr",
                10, 5, Instant.now(), 60,
                null, null, List.of("test"));

        // When
        listener.handleDebateCreated(event);

        // Then
        var captor = ArgumentCaptor.forClass(DebateSessionDocument.class);
        verify(sessionRepository).save(captor.capture());
        var doc = captor.getValue();
        assertThat(doc.getDebateId()).isEqualTo(1);
        assertThat(doc.getTitle()).isEqualTo("Title");
        assertThat(doc.getSlug()).isEqualTo("title");
        assertThat(doc.getDescription()).isEqualTo("desc");
        assertThat(doc.getTopic()).isEqualTo("topic");
        assertThat(doc.getCreator().getUserId()).isEqualTo(10);
        assertThat(doc.getCreator().getFirstName()).isEqualTo("Ali");
        assertThat(doc.getCreator().getLastName()).isEqualTo("Veli");
        assertThat(doc.getCreator().getUserName()).isEqualTo("aliveli");
        assertThat(doc.getStatus()).isEqualTo("DRAFT");
        assertThat(doc.getFormat()).isEqualTo("FREE_FOR_ALL");
        assertThat(doc.getVisibility()).isEqualTo("PUBLIC");
        assertThat(doc.getLanguage()).isEqualTo("tr");
        assertThat(doc.getMaxParticipants()).isEqualTo(10);
        assertThat(doc.getMinUpvotesToWin()).isEqualTo(5);
        assertThat(doc.getDurationMinutes()).isEqualTo(60);
        assertThat(doc.getTags()).containsExactly("test");
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateUpdated_shouldUpdateExistingDocument() {
        // Given
        var existing = DebateSessionDocument.builder()
                .debateId(1).title("Old").slug("old").build();
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(existing));

        var now = Instant.now();
        var event = new DebateUpdatedEvent(1, "NewTitle", "new-title",
                "new-desc", "new-topic", "LIVE", "ONE_VS_ONE", "INVITE_ONLY",
                "en", 4, 10, now, 90, "cover.jpg", "rules", List.of("tag"), false);

        // When
        listener.handleDebateUpdated(event);

        // Then
        assertThat(existing.getTitle()).isEqualTo("NewTitle");
        assertThat(existing.getSlug()).isEqualTo("new-title");
        assertThat(existing.getDescription()).isEqualTo("new-desc");
        assertThat(existing.getTopic()).isEqualTo("new-topic");
        assertThat(existing.getStatus()).isEqualTo("LIVE");
        assertThat(existing.getFormat()).isEqualTo("ONE_VS_ONE");
        assertThat(existing.getVisibility()).isEqualTo("INVITE_ONLY");
        assertThat(existing.getLanguage()).isEqualTo("en");
        assertThat(existing.getMaxParticipants()).isEqualTo(4);
        assertThat(existing.getMinUpvotesToWin()).isEqualTo(10);
        assertThat(existing.getScheduledAt()).isEqualTo(now);
        assertThat(existing.getDurationMinutes()).isEqualTo(90);
        assertThat(existing.getCoverImageUrl()).isEqualTo("cover.jpg");
        assertThat(existing.getRules()).isEqualTo("rules");
        assertThat(existing.getTags()).containsExactly("tag");
        verify(sessionRepository).save(existing);
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateUpdated_documentNotFound_shouldMarkProcessedAndNotSave() {
        // Given
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.empty());
        var event = new DebateUpdatedEvent(1, "NewTitle", null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, false);

        // When
        listener.handleDebateUpdated(event);

        // Then
        verify(sessionRepository, never()).save(any());
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateUpdated_nullFields_shouldNotOverwrite() {
        // Given
        var existing = DebateSessionDocument.builder()
                .debateId(1).title("Old").slug("old").build();
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(existing));

        var event = new DebateUpdatedEvent(1, null, null, null, null,
                null, null, null, null, null, null, null, null,
                null, null, null, false);

        // When
        listener.handleDebateUpdated(event);

        // Then
        assertThat(existing.getTitle()).isEqualTo("Old");
        assertThat(existing.getSlug()).isEqualTo("old");
        verify(sessionRepository).save(existing);
    }

    @Test
    void handleDebateStarted_shouldSetStatusAndStartedAt() {
        // Given
        var existing = DebateSessionDocument.builder().debateId(1).status("SCHEDULED").build();
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(existing));

        var now = Instant.now();
        var event = new DebateStartedEvent(1, "LIVE", now);

        // When
        listener.handleDebateStarted(event);

        // Then
        assertThat(existing.getStatus()).isEqualTo("LIVE");
        assertThat(existing.getStartedAt()).isEqualTo(now);
        verify(sessionRepository).save(existing);
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateStarted_documentNotFound_shouldMarkProcessed() {
        // Given
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.empty());
        var event = new DebateStartedEvent(1, "LIVE", Instant.now());

        // When
        listener.handleDebateStarted(event);

        // Then
        verify(sessionRepository, never()).save(any());
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateCompleted_shouldSetStatusAndEndedAt() {
        // Given
        var existing = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(existing));

        var now = Instant.now();
        var event = new DebateCompletedEvent(1, "COMPLETED", now);

        // When
        listener.handleDebateCompleted(event);

        // Then
        assertThat(existing.getStatus()).isEqualTo("COMPLETED");
        assertThat(existing.getEndedAt()).isEqualTo(now);
        verify(sessionRepository).save(existing);
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateCompleted_documentNotFound_shouldMarkProcessed() {
        // Given
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.empty());
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now());

        // When
        listener.handleDebateCompleted(event);

        // Then
        verify(sessionRepository, never()).save(any());
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateCancelled_shouldSetStatus() {
        // Given
        var existing = DebateSessionDocument.builder().debateId(1).status("DRAFT").build();
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.of(existing));
        var event = new DebateCancelledEvent(1, "CANCELLED");

        // When
        listener.handleDebateCancelled(event);

        // Then
        assertThat(existing.getStatus()).isEqualTo("CANCELLED");
        verify(sessionRepository).save(existing);
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateCancelled_documentNotFound_shouldMarkProcessed() {
        // Given
        when(sessionRepository.findByDebateId(1)).thenReturn(Optional.empty());
        var event = new DebateCancelledEvent(1, "CANCELLED");

        // When
        listener.handleDebateCancelled(event);

        // Then
        verify(sessionRepository, never()).save(any());
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }

    @Test
    void handleDebateDeleted_shouldDeleteAllDocumentsAndMarkProcessed() {
        // Given
        var event = new DebateDeletedEvent(1);

        // When
        listener.handleDebateDeleted(event);

        // Then
        verify(participantDocumentService).deleteByDebateId(1);
        verify(argumentService).deleteByDebateId(1);
        verify(chatService).deleteByDebateId(1);
        verify(sessionRepository).deleteByDebateId(1);
        verify(outboxHelper).markProcessed("1", AggregateType.DEBATE);
    }
}
