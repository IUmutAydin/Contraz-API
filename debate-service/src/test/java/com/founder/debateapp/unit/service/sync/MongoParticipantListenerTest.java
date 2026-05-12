package com.founder.debateapp.unit.service.sync;

import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.event.sync.*;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ParticipantDocumentService;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.listener.mongo.MongoParticipantListener;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MongoParticipantListenerTest {

    @Mock private ParticipantDocumentService participantDocumentService;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private SyncErrorHandler syncErrorHandler;

    @InjectMocks private MongoParticipantListener listener;

    private void setupSyncErrorHandler() {
        doAnswer(inv -> {
            Runnable action = inv.getArgument(1, Runnable.class);
            action.run();
            return null;
        }).when(syncErrorHandler).handle(anyString(), any(Runnable.class));
    }

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    @Test
    void handleParticipantJoined_shouldAddParticipant() {
        setupSyncErrorHandler();
        var user = buildUserEmbed(20);
        when(helper.resolveUserEmbed(20)).thenReturn(user);
        var participantItem = ParticipantItem.builder().participantId(1).user(user)
                .side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build();
        when(documentMapper.toParticipantItem(1, user, "OBSERVER", "PARTICIPANT", "ACCEPTED"))
                .thenReturn(participantItem);
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        listener.handleParticipantJoined(event);

        verify(participantDocumentService).addParticipant(10, participantItem);
        verify(outboxHelper).markProcessed("1", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantInvited_shouldAddParticipant() {
        setupSyncErrorHandler();
        var user = buildUserEmbed(20);
        when(helper.resolveUserEmbed(20)).thenReturn(user);
        var participantItem = ParticipantItem.builder().participantId(2).user(user)
                .side("OBSERVER").role("PARTICIPANT").status("INVITED").build();
        when(documentMapper.toParticipantItem(2, user, "OBSERVER", "PARTICIPANT", "INVITED"))
                .thenReturn(participantItem);
        var event = new ParticipantInvitedEvent(2, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "INVITED");

        listener.handleParticipantInvited(event);

        verify(participantDocumentService).addParticipant(10, participantItem);
        verify(outboxHelper).markProcessed("2", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantAccepted_shouldUpdateStatus() {
        setupSyncErrorHandler();
        var event = new ParticipantAcceptedEvent(3, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        listener.handleParticipantAccepted(event);

        verify(participantDocumentService).updateParticipantStatus(10, 3, "ACCEPTED");
        verify(outboxHelper).markProcessed("3", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantDeclined_shouldUpdateStatus() {
        setupSyncErrorHandler();
        var event = new ParticipantDeclinedEvent(4, 10, 20, "DECLINED");

        listener.handleParticipantDeclined(event);

        verify(participantDocumentService).updateParticipantStatus(10, 4, "DECLINED");
        verify(outboxHelper).markProcessed("4", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantLeft_shouldUpdateStatus() {
        setupSyncErrorHandler();
        var event = new ParticipantLeftEvent(5, 10, 20, "LEFT");

        listener.handleParticipantLeft(event);

        verify(participantDocumentService).updateParticipantStatus(10, 5, "LEFT");
        verify(outboxHelper).markProcessed("5", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantKicked_shouldUpdateStatus() {
        setupSyncErrorHandler();
        var event = new ParticipantKickedEvent(6, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "KICKED");

        listener.handleParticipantKicked(event);

        verify(participantDocumentService).updateParticipantStatus(10, 6, "KICKED");
        verify(outboxHelper).markProcessed("6", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantJoinRequested_shouldAddParticipant() {
        setupSyncErrorHandler();
        var user = buildUserEmbed(20);
        when(helper.resolveUserEmbed(20)).thenReturn(user);
        var participantItem = ParticipantItem.builder().participantId(7).user(user)
                .side("OBSERVER").role("PARTICIPANT").status("JOIN_REQUESTED").build();
        when(documentMapper.toParticipantItem(7, user, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED"))
                .thenReturn(participantItem);
        var event = new ParticipantJoinRequestedEvent(7, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");

        listener.handleParticipantJoinRequested(event);

        verify(participantDocumentService).addParticipant(10, participantItem);
        verify(outboxHelper).markProcessed("7", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRole() {
        setupSyncErrorHandler();
        var event = new ParticipantModeratorAssignedEvent(8, 10, 20, "John", "Doe", "johndoe", "MODERATOR");

        listener.handleParticipantModeratorAssigned(event);

        verify(participantDocumentService).updateParticipantRole(10, 8, "MODERATOR");
        verify(outboxHelper).markProcessed("8", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantModeratorRemoved_shouldUpdateRole() {
        setupSyncErrorHandler();
        var event = new ParticipantModeratorRemovedEvent(9, 10, 20, "John", "Doe", "johndoe", "PARTICIPANT");

        listener.handleParticipantModeratorRemoved(event);

        verify(participantDocumentService).updateParticipantRole(10, 9, "PARTICIPANT");
        verify(outboxHelper).markProcessed("9", AggregateType.PARTICIPANT);
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSide() {
        setupSyncErrorHandler();
        var event = new ParticipantSideChangedEvent(10, 10, 20, "FOR");

        listener.handleParticipantSideChanged(event);

        verify(participantDocumentService).updateParticipantSide(10, 10, "FOR");
        verify(outboxHelper).markProcessed("10", AggregateType.PARTICIPANT);
    }
}
