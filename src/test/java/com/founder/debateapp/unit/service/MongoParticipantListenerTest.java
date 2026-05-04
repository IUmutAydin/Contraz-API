package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.listener.mongo.MongoParticipantListener;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MongoParticipantListenerTest {

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @Mock
    private OutboxHelper outboxHelper;

    @Mock
    private SyncErrorHandler errorHandler;

    @InjectMocks
    private MongoParticipantListener listener;

    @BeforeEach
    void setUp() {
        lenient().doAnswer(inv -> {
            ((Runnable) inv.getArgument(1)).run();
            return null;
        }).when(errorHandler).handle(anyString(), any(Runnable.class));
    }

    @Test
    void handleParticipantJoined_shouldAddParticipantAndEvent() {
        // Given
        var event = new ParticipantJoinedEvent(100, 1, 10,
                "Ali", "Veli", "aliveli",
                "FOR", "PARTICIPANT", "ACCEPTED");

        // When
        listener.handleParticipantJoined(event);

        // Then
        var itemCaptor = ArgumentCaptor.forClass(ParticipantItem.class);
        verify(participantDocumentService).addParticipant(eq(1), itemCaptor.capture());
        var item = itemCaptor.getValue();
        assertThat(item.getParticipantId()).isEqualTo(100);
        assertThat(item.getUser().getUserId()).isEqualTo(10);
        assertThat(item.getUser().getFirstName()).isEqualTo("Ali");
        assertThat(item.getUser().getLastName()).isEqualTo("Veli");
        assertThat(item.getUser().getUserName()).isEqualTo("aliveli");
        assertThat(item.getSide()).isEqualTo("FOR");
        assertThat(item.getRole()).isEqualTo("PARTICIPANT");
        assertThat(item.getStatus()).isEqualTo("ACCEPTED");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        var eventItem = eventItemCaptor.getValue();
        assertThat(eventItem.getParticipantId()).isEqualTo(100);
        assertThat(eventItem.getEvent()).isEqualTo("JOINED");
        assertThat(eventItem.getTimestamp()).isNotNull();

        verify(outboxHelper).markProcessed("100", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantInvited_shouldAddParticipantAndEvent() {
        // Given
        var event = new ParticipantInvitedEvent(101, 1, 10,
                "Ali", "Veli", "aliveli",
                "AGAINST", "PARTICIPANT", "INVITED");

        // When
        listener.handleParticipantInvited(event);

        // Then
        var itemCaptor = ArgumentCaptor.forClass(ParticipantItem.class);
        verify(participantDocumentService).addParticipant(eq(1), itemCaptor.capture());
        var item = itemCaptor.getValue();
        assertThat(item.getParticipantId()).isEqualTo(101);
        assertThat(item.getSide()).isEqualTo("AGAINST");
        assertThat(item.getStatus()).isEqualTo("INVITED");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("INVITED");

        verify(outboxHelper).markProcessed("101", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantAccepted_shouldUpdateStatusAndAddEvent() {
        // Given
        var event = new ParticipantAcceptedEvent(102, 1, 10,
                "Ali", "Veli", "aliveli",
                "FOR", "PARTICIPANT", "ACCEPTED");

        // When
        listener.handleParticipantAccepted(event);

        // Then
        verify(participantDocumentService).updateParticipantStatus(1, 102, "ACCEPTED");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("ACCEPTED");

        verify(outboxHelper).markProcessed("102", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantLeft_shouldUpdateStatusAndAddEvent() {
        // Given
        var event = new ParticipantLeftEvent(103, 1, 10, "LEFT");

        // When
        listener.handleParticipantLeft(event);

        // Then
        verify(participantDocumentService).updateParticipantStatus(1, 103, "LEFT");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("LEFT");
        assertThat(eventItemCaptor.getValue().getUser().getUserId()).isEqualTo(10);

        verify(outboxHelper).markProcessed("103", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantKicked_shouldUpdateStatusAndAddEvent() {
        // Given
        var event = new ParticipantKickedEvent(104, 1, 10,
                "Ali", "Veli", "aliveli",
                "FOR", "PARTICIPANT", "KICKED");

        // When
        listener.handleParticipantKicked(event);

        // Then
        verify(participantDocumentService).updateParticipantStatus(1, 104, "KICKED");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("KICKED");
        assertThat(eventItemCaptor.getValue().getUser().getUserId()).isEqualTo(10);

        verify(outboxHelper).markProcessed("104", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantJoinRequested_shouldAddParticipantAndEvent() {
        // Given
        var event = new ParticipantJoinRequestedEvent(105, 1, 10,
                "Ali", "Veli", "aliveli",
                "FOR", "PARTICIPANT", "JOIN_REQUESTED");

        // When
        listener.handleParticipantJoinRequested(event);

        // Then
        var itemCaptor = ArgumentCaptor.forClass(ParticipantItem.class);
        verify(participantDocumentService).addParticipant(eq(1), itemCaptor.capture());
        var item = itemCaptor.getValue();
        assertThat(item.getStatus()).isEqualTo("JOIN_REQUESTED");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("JOIN_REQUESTED");

        verify(outboxHelper).markProcessed("105", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRoleAndAddEvent() {
        // Given
        var event = new ParticipantModeratorAssignedEvent(106, 1, 10,
                "Ali", "Veli", "aliveli", "MODERATOR");

        // When
        listener.handleParticipantModeratorAssigned(event);

        // Then
        verify(participantDocumentService).updateParticipantRole(1, 106, "MODERATOR");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("MODERATOR_ASSIGNED");
        assertThat(eventItemCaptor.getValue().getUser().getFirstName()).isEqualTo("Ali");

        verify(outboxHelper).markProcessed("106", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantModeratorRemoved_shouldUpdateRoleAndAddEvent() {
        // Given
        var event = new ParticipantModeratorRemovedEvent(107, 1, 10,
                "Ali", "Veli", "aliveli", "PARTICIPANT");

        // When
        listener.handleParticipantModeratorRemoved(event);

        // Then
        verify(participantDocumentService).updateParticipantRole(1, 107, "PARTICIPANT");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("MODERATOR_REMOVED");

        verify(outboxHelper).markProcessed("107", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSideAndAddEvent() {
        // Given
        var event = new ParticipantSideChangedEvent(108, 1, 10, "AGAINST");

        // When
        listener.handleParticipantSideChanged(event);

        // Then
        verify(participantDocumentService).updateParticipantSide(1, 108, "AGAINST");

        var eventItemCaptor = ArgumentCaptor.forClass(EventItem.class);
        verify(participantDocumentService).addEvent(eq(1), eventItemCaptor.capture());
        assertThat(eventItemCaptor.getValue().getEvent()).isEqualTo("SIDE_CHANGED");
        assertThat(eventItemCaptor.getValue().getUser().getUserId()).isEqualTo(10);

        verify(outboxHelper).markProcessed("108", AggregateType.PARTICIPANT);
    }
}
