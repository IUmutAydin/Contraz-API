package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.fixture.DebateFixture;
import com.founder.debateapp.fixture.UserFixture;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.service.core.participant.ParticipantService;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParticipantServiceTest {

    @Mock
    private DebateParticipantRepository participantRepository;

    @Mock
    private DebateRepository debateRepository;

    @Mock
    private EventMapper eventMapper;

    @Mock
    private DebateMapper debateMapper;

    @Mock
    private OutboxHelper outboxHelper;

    @InjectMocks
    private ParticipantService participantService;

    @Test
    void join_publicDebate_shouldJoin() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());
        ParticipantJoinRequest request = new ParticipantJoinRequest(ParticipantSide.FOR);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.empty());
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(invocation -> {
            DebateParticipant p = invocation.getArgument(0);
            p.setId(10);
            return p;
        });
        when(debateMapper.toParticipantResponse(any(DebateParticipant.class))).thenReturn(
                new ParticipantResponse(10, 2, "first", "last", "user", "FOR", "PARTICIPANT", "ACCEPTED", null));

        ParticipantResponse response = participantService.join(1, user, request);

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("ACCEPTED");
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_JOINED), any());
    }

    @Test
    void join_inviteOnlyDebate_shouldCreateJoinRequest() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.inviteOnlyDebate(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.empty());
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(invocation -> {
            DebateParticipant p = invocation.getArgument(0);
            p.setId(10);
            return p;
        });
        when(debateMapper.toParticipantResponse(any(DebateParticipant.class))).thenReturn(
                new ParticipantResponse(10, 2, "first", "last", "user", "FOR", "PARTICIPANT", "JOIN_REQUESTED", null));

        ParticipantResponse response = participantService.join(1, user, new ParticipantJoinRequest(ParticipantSide.FOR));

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("JOIN_REQUESTED");
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_JOIN_REQUESTED), any());
    }

    @Test
    void join_alreadyActiveParticipant_shouldThrow() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());
        DebateParticipant existing = DebateParticipant.builder()
                .id(10).debate(debate).user(user).status(ParticipantStatus.ACCEPTED).build();

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> participantService.join(1, user, new ParticipantJoinRequest(ParticipantSide.FOR)))
                .isInstanceOf(AlreadyParticipantException.class)
                .hasMessage("User is already a participant or has a pending request");

        verify(participantRepository, never()).save(any());
    }

    @Test
    void join_kickedUser_shouldCreateJoinRequest() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());
        DebateParticipant existing = DebateParticipant.builder()
                .id(10).debate(debate).user(user).status(ParticipantStatus.KICKED).build();

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(existing));
        when(debateMapper.toParticipantResponse(any(DebateParticipant.class))).thenReturn(
                new ParticipantResponse(10, 2, "first", "last", "user", null, "PARTICIPANT", "JOIN_REQUESTED", null));

        ParticipantResponse response = participantService.join(1, user, null);

        assertThat(response.status()).isEqualTo("JOIN_REQUESTED");
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_JOIN_REQUESTED), any());
    }

    @Test
    void invite_byCreator_shouldInvite() {
        User creator = UserFixture.creator();
        Debate debate = DebateFixture.withId(1, creator);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(2), anyList())).thenReturn(false);
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(invocation -> {
            DebateParticipant p = invocation.getArgument(0);
            p.setId(11);
            return p;
        });
        when(debateMapper.toParticipantResponse(any(DebateParticipant.class))).thenReturn(
                new ParticipantResponse(11, 2, "first", "last", "user", "AGAINST", "PARTICIPANT", "INVITED", null));

        ParticipantResponse response = participantService.invite(1, creator, new ParticipantInviteRequest(2, ParticipantSide.AGAINST));

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("INVITED");
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(11), eq(EventType.PARTICIPANT_INVITED), any());
    }

    @Test
    void invite_notByCreatorOrModerator_shouldThrow() {
        User stranger = UserFixture.stranger();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(4), anyList()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.invite(1, stranger, new ParticipantInviteRequest(5, ParticipantSide.FOR)))
                .isInstanceOf(NotCreatorOrModeratorException.class);

        verify(participantRepository, never()).save(any());
    }

    @Test
    void accept_invitedUser_shouldAccept() {
        User user = UserFixture.participant();
        DebateParticipant participant = DebateParticipant.builder()
                .id(10)
                .debate(DebateFixture.withId(1, UserFixture.creator()))
                .user(user)
                .side(ParticipantSide.FOR)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.INVITED)
                .build();

        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(participant));
        when(participantRepository.save(any(DebateParticipant.class))).thenReturn(participant);
        when(debateMapper.toParticipantResponse(any(DebateParticipant.class))).thenReturn(
                new ParticipantResponse(10, 2, "first", "last", "user", "FOR", "PARTICIPANT", "ACCEPTED", null));

        ParticipantResponse response = participantService.accept(1, user);

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("ACCEPTED");
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_ACCEPTED), any());
    }

    @Test
    void accept_notInvited_shouldThrow() {
        User user = UserFixture.participant();
        DebateParticipant participant = DebateParticipant.builder()
                .id(10)
                .user(user)
                .status(ParticipantStatus.ACCEPTED)
                .build();

        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.accept(1, user))
                .isInstanceOf(InvalidDebateStatusException.class)
                .hasMessage("Only invited participants can accept");

        verify(participantRepository, never()).save(any());
    }

    @Test
    void decline_shouldSetDeclined() {
        User user = UserFixture.participant();
        DebateParticipant participant = DebateParticipant.builder()
                .id(10)
                .debate(DebateFixture.withId(1, UserFixture.creator()))
                .user(user)
                .status(ParticipantStatus.INVITED)
                .build();

        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(participant));

        participantService.decline(1, user);

        verify(participantRepository).save(argThat(p -> p.getStatus() == ParticipantStatus.DECLINED));
    }

    @Test
    void leave_nonCreator_shouldLeave() {
        User user = UserFixture.participant();
        DebateParticipant participant = DebateParticipant.builder()
                .id(10)
                .debate(DebateFixture.withId(1, UserFixture.creator()))
                .user(user)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.ACCEPTED)
                .build();

        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(participant));

        participantService.leave(1, user);

        verify(participantRepository).save(argThat(p -> p.getStatus() == ParticipantStatus.LEFT));
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_LEFT), any());
    }

    @Test
    void leave_creator_shouldThrow() {
        User creator = UserFixture.creator();
        DebateParticipant participant = DebateParticipant.builder()
                .id(10)
                .debate(DebateFixture.withId(1, creator))
                .user(creator)
                .role(ParticipantRole.CREATOR)
                .status(ParticipantStatus.ACCEPTED)
                .build();

        when(participantRepository.findByDebateIdAndUserId(1, 1)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.leave(1, creator))
                .isInstanceOf(CreatorRoleCannotBeRemovedException.class)
                .hasMessage("Creator cannot leave the debate");

        verify(participantRepository, never()).save(any());
    }

    @Test
    void kick_byCreator_shouldKick() {
        User creator = UserFixture.creator();
        User target = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, creator);
        DebateParticipant targetParticipant = DebateParticipant.builder()
                .id(10).debate(debate).user(target).role(ParticipantRole.PARTICIPANT).status(ParticipantStatus.ACCEPTED).build();

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(targetParticipant));

        participantService.kick(1, 2, creator);

        verify(participantRepository).save(argThat(p -> p.getStatus() == ParticipantStatus.KICKED));
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_LEFT), any());
    }

    @Test
    void kick_notByCreatorOrModerator_shouldThrow() {
        User stranger = UserFixture.stranger();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(4), anyList()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.kick(1, 2, stranger))
                .isInstanceOf(NotCreatorOrModeratorException.class);

        verify(participantRepository, never()).save(any());
    }
}
