package com.founder.debateservice.unit.kafka.consumer.debate;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.participant.ParticipantUnkickedEvent;
import com.founder.debateservice.kafka.consumer.debate.DebateMongoConsumer;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ParticipantDocumentService;
import com.founder.debateservice.service.document.SessionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateMongoConsumerTest {

    @Mock private DebateSessionMongoRepository sessionRepository;
    @Mock private ParticipantDocumentService participantDocumentService;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateDocumentHelper helper;
    @Mock private SessionService sessionService;

    @InjectMocks private DebateMongoConsumer consumer;

    private UserEmbed buildUserEmbed(Integer userId) {
        return UserEmbed.builder().userId(userId).firstName("John").lastName("Doe").userName("johndoe").build();
    }

    private DebateSessionDocument buildSessionDoc(Integer debateId) {
        return DebateSessionDocument.builder()
                .debateId(debateId).title("Test")
                .status("DRAFT").format("ONE_VS_ONE").visibility("PUBLIC")
                .creator(buildUserEmbed(1))
                .tags(List.of()).deleted(false).build();
    }

    @Test
    void handleDebateCreated_shouldSaveSessionAndAddCreatorParticipant() {
        var event = new DebateCreatedEvent(1, "Test", "desc", 10, null,
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of());
        var creator = buildUserEmbed(10);
        when(helper.resolveUserEmbed(10)).thenReturn(creator);
        var sessionDoc = buildSessionDoc(1);
        when(documentMapper.toDebateSessionDocument(event, creator)).thenReturn(sessionDoc);
        when(sessionRepository.save(any())).thenReturn(sessionDoc);

        consumer.handleDebateCreated(event);

        verify(sessionRepository).save(any(DebateSessionDocument.class));
        verify(participantDocumentService).addParticipant(eq(1), any(ParticipantItem.class));
    }

    @Test
    void handleDebateUpdated_shouldDelegateToSessionService() {
        var event = new DebateUpdatedEvent(1, "Updated", "desc", 100, Instant.now(), "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, List.of("tag1"), false);

        consumer.handleDebateUpdated(event);

        verify(sessionService).updateFromEvent(event);
        verifyNoInteractions(sessionRepository, documentMapper, helper, participantDocumentService);
    }

    @Test
    void handleDebateStarted_shouldUpdateStatusAndStartedAt() {
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var startedAt = Instant.now();
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC", List.of(), 100, Instant.now(), "LIVE", startedAt, List.of());

        consumer.handleDebateStarted(event);

        verify(sessionRepository).save(sessionDoc);
    }

    @Test
    void handleDebateCompleted_shouldUpdateStatusAndEndedAt() {
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var endedAt = Instant.now();
        var event = new DebateCompletedEvent(1, "COMPLETED", endedAt, "Test", "ONE_VS_ONE", "PUBLIC", List.of(100));

        consumer.handleDebateCompleted(event);

        verify(sessionRepository).save(sessionDoc);
    }

    @Test
    void handleDebateCancelled_shouldUpdateStatus() {
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var event = new DebateCancelledEvent(1, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(100));

        consumer.handleDebateCancelled(event);

        verify(sessionRepository).save(sessionDoc);
    }

    @Test
    void handleDebateDeleted_shouldSetDeletedTrue() {
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var event = new DebateDeletedEvent(1);

        consumer.handleDebateDeleted(event);

        verify(sessionRepository).save(sessionDoc);
    }

    @Test
    void handleParticipantJoined_shouldAddParticipant() {
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "ACCEPTED");
        var user = buildUserEmbed(20);
        when(documentMapper.toUserEmbed(event)).thenReturn(user);
        var participantItem = ParticipantItem.builder().participantId(1).user(user)
                .side("OBSERVER").role("PARTICIPANT").status("ACCEPTED").build();
        when(documentMapper.toParticipantItem(1, user, "OBSERVER", "PARTICIPANT", "ACCEPTED"))
                .thenReturn(participantItem);

        consumer.handleParticipantJoined(event);

        verify(documentMapper).toUserEmbed(event);
        verifyNoInteractions(helper);
        verify(participantDocumentService).addParticipant(10, participantItem);
    }

    @Test
    void handleParticipantInvited_shouldReplaceParticipantWithInvitedState() {
        var event = new ParticipantInvitedEvent(1, 10, 20, "John", "Doe", "johndoe",
                "picture-20", "OBSERVER", "PARTICIPANT", "INVITED", "Test Debate");
        var user = buildUserEmbed(20);
        when(documentMapper.toUserEmbed(event)).thenReturn(user);
        var participantItem = ParticipantItem.builder().participantId(1).user(user)
                .side("OBSERVER").role("PARTICIPANT").status("INVITED").build();
        when(documentMapper.toParticipantItem(1, user, "OBSERVER", "PARTICIPANT", "INVITED"))
                .thenReturn(participantItem);

        consumer.handleParticipantInvited(event);

        verify(documentMapper).toUserEmbed(event);
        verifyNoInteractions(helper);
        verify(participantDocumentService).addParticipant(10, participantItem);
    }

    @Test
    void handleParticipantAccepted_shouldUpdateStatus() {
        var event = new ParticipantAcceptedEvent(3, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "ACCEPTED", "Test Debate");

        consumer.handleParticipantAccepted(event);

        verify(participantDocumentService).updateParticipantStatus(10, 3, "ACCEPTED");
    }

    @Test
    void handleParticipantDeclined_shouldUpdateStatus() {
        var event = new ParticipantDeclinedEvent(4, 10, 20, "OBSERVER", "PARTICIPANT", "DECLINED",
                "John", "Doe", "johndoe", "picture-20", List.of(10), "Test Debate");

        consumer.handleParticipantDeclined(event);

        verify(participantDocumentService).updateParticipantStatus(10, 4, "DECLINED");
    }

    @Test
    void handleParticipantLeft_shouldUpdateStatusAndResetRole() {
        var event = new ParticipantLeftEvent(5, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");

        consumer.handleParticipantLeft(event);

        verify(participantDocumentService).updateParticipantStatusAndRole(10, 5, "LEFT", "PARTICIPANT");
        verify(participantDocumentService).updateParticipantSide(10, 5, "OBSERVER");
    }

    @Test
    void handleParticipantKicked_shouldUpdateStatusRoleAndSide() {
        var event = new ParticipantKickedEvent(6, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "KICKED", "Test Debate");

        consumer.handleParticipantKicked(event);

        verify(participantDocumentService).updateParticipantStatusAndRole(10, 6, "KICKED", "PARTICIPANT");
        verify(participantDocumentService).updateParticipantSide(10, 6, "OBSERVER");
    }

    @Test
    void handleParticipantUnkicked_shouldUpdateStatus() {
        var event = new ParticipantUnkickedEvent(7, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");

        consumer.handleParticipantUnkicked(event);

        verify(participantDocumentService).updateParticipantStatusAndRole(10, 7, "LEFT", "PARTICIPANT");
        verify(participantDocumentService).updateParticipantSide(10, 7, "OBSERVER");
    }

    @Test
    void handleLegacyParticipantEvents_shouldPreservePreviousMongoBehavior() {
        consumer.handleParticipantLeft(new ParticipantLeftEvent(5, 10, 20, "Jane", "Doe", "janedoe",
                "picture-20", null, null, "LEFT"));
        consumer.handleParticipantUnkicked(new ParticipantUnkickedEvent(7, 10, 20, "Jane", "Doe", "janedoe",
                "picture-20", null, null, "LEFT"));

        verify(participantDocumentService).updateParticipantStatusAndRole(10, 5, "LEFT", "PARTICIPANT");
        verify(participantDocumentService).updateParticipantSide(10, 5, "OBSERVER");
        verify(participantDocumentService).updateParticipantStatus(10, 7, "LEFT");
        verify(participantDocumentService).updateParticipantSide(10, 7, "OBSERVER");
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRole() {
        var event = new ParticipantModeratorAssignedEvent(8, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "FOR", "MODERATOR", "ACCEPTED", "Test Debate");

        consumer.handleParticipantModeratorAssigned(event);

        verify(participantDocumentService).updateParticipantRole(10, 8, "MODERATOR");
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSide() {
        var event = new ParticipantSideChangedEvent(10, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "FOR", "PARTICIPANT", "ACCEPTED", "Test Debate");

        consumer.handleParticipantSideChanged(event);

        verify(participantDocumentService).updateParticipantSide(10, 10, "FOR");
    }

    @Test
    void handleDebateDepleted_shouldUpdateStatusAndEndedAt() {
        var sessionDoc = buildSessionDoc(1);
        when(sessionRepository.findByDebateIdIncludingDeleted(1)).thenReturn(Optional.of(sessionDoc));
        when(sessionRepository.save(any())).thenReturn(sessionDoc);
        var endedAt = Instant.now();
        var event = new DebateDepletedEvent(1, "DEPLETED", endedAt, "Test", "ONE_VS_ONE", "PUBLIC", List.of(100));

        consumer.handleDebateDepleted(event);

        verify(sessionRepository).save(sessionDoc);
    }

}
