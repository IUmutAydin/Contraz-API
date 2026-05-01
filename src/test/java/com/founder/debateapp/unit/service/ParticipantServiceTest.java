package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.OperationNotPermittedException;
import com.founder.debateapp.fixture.DebateFixture;
import com.founder.debateapp.fixture.UserFixture;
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
    private OutboxHelper outboxHelper;

    @InjectMocks
    private ParticipantService participantService;

    @Test
    void join_publicDebate_shouldJoin() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());
        ParticipantJoinRequest request = new ParticipantJoinRequest(ParticipantSide.FOR);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(2), anyList())).thenReturn(false);
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(invocation -> {
            DebateParticipant p = invocation.getArgument(0);
            p.setId(10);
            return p;
        });

        ParticipantResponse response = participantService.join(1, user, request);

        assertThat(response).isNotNull();
        assertThat(response.userId()).isEqualTo(2);
        assertThat(response.side()).isEqualTo("FOR");
        assertThat(response.role()).isEqualTo("PARTICIPANT");
        assertThat(response.status()).isEqualTo("ACCEPTED");
        verify(participantRepository).save(any(DebateParticipant.class));
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_JOINED), any());
    }

    @Test
    void join_nonPublicDebate_shouldThrow() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.inviteOnlyDebate(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> participantService.join(1, user, new ParticipantJoinRequest(ParticipantSide.FOR)))
                .isInstanceOf(OperationNotPermittedException.class)
                .hasMessage("This debate requires an invitation to join");

        verify(participantRepository, never()).save(any());
    }

    @Test
    void join_alreadyParticipant_shouldThrow() {
        User user = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(2), anyList())).thenReturn(true);

        assertThatThrownBy(() -> participantService.join(1, user, new ParticipantJoinRequest(ParticipantSide.FOR)))
                .isInstanceOf(OperationNotPermittedException.class)
                .hasMessage("User is already a participant");

        verify(participantRepository, never()).save(any());
    }

    @Test
    void invite_byCreator_shouldInvite() {
        User creator = UserFixture.creator();
        Debate debate = DebateFixture.withId(1, creator);
        ParticipantInviteRequest request = new ParticipantInviteRequest(2, ParticipantSide.AGAINST);

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(2), anyList())).thenReturn(false);
        when(participantRepository.save(any(DebateParticipant.class))).thenAnswer(invocation -> {
            DebateParticipant p = invocation.getArgument(0);
            p.setId(11);
            return p;
        });

        ParticipantResponse response = participantService.invite(1, creator, request);

        assertThat(response).isNotNull();
        assertThat(response.userId()).isEqualTo(2);
        assertThat(response.side()).isEqualTo("AGAINST");
        assertThat(response.status()).isEqualTo("INVITED");
        verify(participantRepository).save(any(DebateParticipant.class));
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(11), eq(EventType.PARTICIPANT_INVITED), any());
    }

    @Test
    void invite_notByCreator_shouldThrow() {
        User stranger = UserFixture.stranger();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> participantService.invite(1, stranger, new ParticipantInviteRequest(3, ParticipantSide.FOR)))
                .isInstanceOf(OperationNotPermittedException.class)
                .hasMessage("Only the creator can perform this action");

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

        ParticipantResponse response = participantService.accept(1, user);

        assertThat(response).isNotNull();
        assertThat(response.status()).isEqualTo("ACCEPTED");
        verify(participantRepository).save(any(DebateParticipant.class));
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
                .isInstanceOf(OperationNotPermittedException.class)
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
                .isInstanceOf(OperationNotPermittedException.class)
                .hasMessage("Creator cannot leave the debate");

        verify(participantRepository, never()).save(any());
    }

    @Test
    void kick_byCreator_shouldKick() {
        User creator = UserFixture.creator();
        User target = UserFixture.participant();
        Debate debate = DebateFixture.withId(1, creator);
        DebateParticipant participant = DebateParticipant.builder()
                .id(10)
                .debate(debate)
                .user(target)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.ACCEPTED)
                .build();

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 2)).thenReturn(Optional.of(participant));

        participantService.kick(1, 2, creator);

        verify(participantRepository).save(argThat(p -> p.getStatus() == ParticipantStatus.KICKED));
        verify(outboxHelper).publishAndSave(eq(AggregateType.PARTICIPANT), eq(10), eq(EventType.PARTICIPANT_LEFT), any());
    }

    @Test
    void kick_notByCreator_shouldThrow() {
        User stranger = UserFixture.stranger();
        Debate debate = DebateFixture.withId(1, UserFixture.creator());

        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> participantService.kick(1, 2, stranger))
                .isInstanceOf(OperationNotPermittedException.class)
                .hasMessage("Only the creator can perform this action");

        verify(participantRepository, never()).save(any());
    }
}
