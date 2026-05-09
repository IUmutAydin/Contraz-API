package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.exception.error.debate.*;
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

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ParticipantServiceTest {

    @Mock private DebateParticipantRepository participantRepository;
    @Mock private DebateRepository debateRepository;
    @Mock private EventMapper eventMapper;
    @Mock private DebateMapper debateMapper;
    @Mock private OutboxHelper outboxHelper;

    @InjectMocks private ParticipantService participantService;

    private Debate buildDebate(Integer id, Integer creatorId, DebateVisibility visibility, int maxParticipants) {
        return Debate.builder()
                .id(id).creatorId(creatorId).title("Debate").slug("debate")
                .status(DebateStatus.DRAFT).visibility(visibility)
                .maxParticipants(maxParticipants).build();
    }

    private DebateParticipant buildParticipant(Integer id, Integer debateId, Integer userId,
                                                 ParticipantSide side, ParticipantRole role, ParticipantStatus status) {
        return DebateParticipant.builder()
                .id(id).debate(Debate.builder().id(debateId).build())
                .userId(userId).side(side).role(role).status(status).build();
    }

    @Test
    void join_publicDebate_newUser_shouldAutoAccept() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            p.setId(1);
            return p;
        });
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "FOR", "PARTICIPANT", "ACCEPTED", null)
        );

        var result = participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.FOR));

        assertThat(result.status()).isEqualTo("ACCEPTED");
        verify(outboxHelper).publishAndSave(any(), anyInt(), eq(com.founder.debateapp.entity.outbox.EventType.PARTICIPANT_JOINED), any());
    }

    @Test
    void join_inviteOnlyDebate_newUser_shouldSetJoinRequested() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            p.setId(1);
            return p;
        });
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, null, "PARTICIPANT", "JOIN_REQUESTED", null)
        );

        var result = participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.AGAINST));

        assertThat(result.status()).isEqualTo("JOIN_REQUESTED");
    }

    @Test
    void join_alreadyActiveParticipant_shouldThrowAlreadyParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var existing = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.AGAINST)))
                .isInstanceOf(AlreadyParticipantException.class);
    }

    @Test
    void join_kickedUser_rejoinPublic_shouldSetAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var kicked = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.KICKED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(kicked));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "AGAINST", "PARTICIPANT", "ACCEPTED", null)
        );

        var result = participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.AGAINST));

        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void join_kickedUser_rejoinInviteOnly_shouldSetJoinRequested() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var kicked = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.KICKED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(kicked));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, null, "PARTICIPANT", "JOIN_REQUESTED", null)
        );

        var result = participantService.join(1, 20, null);

        assertThat(result.status()).isEqualTo("JOIN_REQUESTED");
    }

    @Test
    void join_completedDebate_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        debate.setStatus(DebateStatus.COMPLETED);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        assertThatThrownBy(() -> participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.FOR)))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void join_fullDebate_nonObserver_shouldThrowDebateFull() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(2L);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateFullException.class);
    }

    @Test
    void join_fullDebate_observer_shouldNotThrow() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());
        when(participantRepository.save(any())).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            p.setId(1);
            return p;
        });
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "OBSERVER", "PARTICIPANT", "ACCEPTED", null)
        );

        var result = participantService.join(1, 20, new ParticipantJoinRequest(ParticipantSide.OBSERVER));

        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void invite_byCreator_nonObserver_shouldCreateInvitedParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(20), anyList())).thenReturn(false);
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            p.setId(5);
            return p;
        });
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(5, 20, null, null, null, "FOR", "PARTICIPANT", "INVITED", null)
        );

        var result = participantService.invite(1, 10, new ParticipantInviteRequest(20, ParticipantSide.FOR));

        assertThat(result.status()).isEqualTo("INVITED");
        assertThat(result.userId()).isEqualTo(20);
    }

    @Test
    void invite_observer_shouldSkipCapacityCheck() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 2);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(20), anyList())).thenReturn(false);
        when(participantRepository.save(any())).thenAnswer(inv -> {
            var p = inv.getArgument(0, DebateParticipant.class);
            p.setId(5);
            return p;
        });
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(5, 20, null, null, null, "OBSERVER", "PARTICIPANT", "INVITED", null)
        );

        var result = participantService.invite(1, 10, new ParticipantInviteRequest(20, ParticipantSide.OBSERVER));

        assertThat(result.status()).isEqualTo("INVITED");
    }

    @Test
    void invite_alreadyActiveParticipant_shouldThrowAlreadyParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(eq(1), eq(20), anyList())).thenReturn(true);

        assertThatThrownBy(() -> participantService.invite(1, 10, new ParticipantInviteRequest(20, ParticipantSide.FOR)))
                .isInstanceOf(AlreadyParticipantException.class);
    }

    @Test
    void invite_notCreatorOrModerator_shouldThrowNotCreatorOrModerator() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(99), anyList()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.invite(1, 99, new ParticipantInviteRequest(20, ParticipantSide.FOR)))
                .isInstanceOf(NotCreatorOrModeratorException.class);
    }

    @Test
    void accept_invitedParticipant_shouldSetAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenReturn(participant);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "FOR", "PARTICIPANT", "ACCEPTED", null)
        );

        var result = participantService.accept(1, 20);

        assertThat(result.status()).isEqualTo("ACCEPTED");
        verify(outboxHelper).publishAndSave(any(), anyInt(), eq(com.founder.debateapp.entity.outbox.EventType.PARTICIPANT_ACCEPTED), any());
    }

    @Test
    void accept_notInvited_shouldThrowInvalidStatus() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.accept(1, 20))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void accept_noParticipant_shouldThrowNotParticipant() {
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.accept(1, 20))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void accept_fullDebate_nonObserver_shouldThrowDebateFull() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(2L);

        assertThatThrownBy(() -> participantService.accept(1, 20))
                .isInstanceOf(DebateFullException.class);
    }

    @Test
    void accept_fullDebate_observer_shouldSucceed() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 2);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var participant = buildParticipant(1, 1, 20, ParticipantSide.OBSERVER, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));
        when(participantRepository.save(any())).thenReturn(participant);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "OBSERVER", "PARTICIPANT", "ACCEPTED", null)
        );

        var result = participantService.accept(1, 20);

        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void approve_joinRequestedByCreator_shouldSetAccepted() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var participant = buildParticipant(1, 1, 20, null, ParticipantRole.PARTICIPANT, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));
        when(participantRepository.countByDebateIdAndStatusInAndSideNot(eq(1), anyList(), eq(ParticipantSide.OBSERVER))).thenReturn(1L);
        when(participantRepository.save(any())).thenReturn(participant);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, null, "PARTICIPANT", "ACCEPTED", null)
        );

        var result = participantService.approve(1, 20, 10);

        assertThat(result.status()).isEqualTo("ACCEPTED");
    }

    @Test
    void approve_notJoinRequested_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.INVITE_ONLY, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var participant = buildParticipant(1, 1, 20, null, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.approve(1, 20, 10))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void decline_invitedParticipant_shouldSetDeclined() {
        var participant = buildParticipant(1, 1, 20, null, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));

        participantService.decline(1, 20);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.DECLINED);
        verify(participantRepository).save(participant);
    }

    @Test
    void leave_participant_shouldSetLeft() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));

        participantService.leave(1, 20);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        verify(outboxHelper).publishAndSave(any(), anyInt(), eq(com.founder.debateapp.entity.outbox.EventType.PARTICIPANT_LEFT), any());
    }

    @Test
    void leave_moderator_shouldStripModeratorRole() {
        var participant = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(participant));

        participantService.leave(1, 20);

        assertThat(participant.getStatus()).isEqualTo(ParticipantStatus.LEFT);
        assertThat(participant.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    void leave_creator_shouldThrowCreatorRoleCannotBeRemoved() {
        var participant = buildParticipant(1, 1, 10, ParticipantSide.FOR, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 10)).thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> participantService.leave(1, 10))
                .isInstanceOf(CreatorRoleCannotBeRemovedException.class);
    }

    @Test
    void kick_byModerator_shouldSetKicked() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var moderator = buildParticipant(2, 1, 30, null, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(30), anyList()))
                .thenReturn(Optional.of(moderator));
        var target = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));

        participantService.kick(1, 20, 30);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.KICKED);
    }

    @Test
    void kick_moderator_shouldStripRole() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));

        participantService.kick(1, 20, 10);

        assertThat(target.getStatus()).isEqualTo(ParticipantStatus.KICKED);
        assertThat(target.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    void kick_creator_shouldThrowCreatorRoleCannotBeRemoved() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(eq(1), eq(30), anyList()))
                .thenReturn(Optional.of(buildParticipant(2, 1, 30, null, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED)));
        var creator = buildParticipant(1, 1, 10, null, ParticipantRole.CREATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 10)).thenReturn(Optional.of(creator));

        assertThatThrownBy(() -> participantService.kick(1, 10, 30))
                .isInstanceOf(CreatorRoleCannotBeRemovedException.class);
    }

    @Test
    void assignModerator_byCreator_acceptedParticipant_shouldSetModerator() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var target = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));
        when(participantRepository.save(any())).thenReturn(target);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "FOR", "MODERATOR", "ACCEPTED", null)
        );

        var result = participantService.assignModerator(1, 20, 10);

        assertThat(target.getRole()).isEqualTo(ParticipantRole.MODERATOR);
    }

    @Test
    void assignModerator_notAccepted_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.PARTICIPANT, ParticipantStatus.INVITED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> participantService.assignModerator(1, 20, 10))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void removeModerator_byCreator_shouldSetParticipant() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.MODERATOR, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));
        when(participantRepository.save(any())).thenReturn(target);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, null, "PARTICIPANT", "ACCEPTED", null)
        );

        participantService.removeModerator(1, 20, 10);

        assertThat(target.getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    void removeModerator_notModerator_shouldThrowInvalidStatus() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var target = buildParticipant(1, 1, 20, null, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));

        assertThatThrownBy(() -> participantService.removeModerator(1, 20, 10))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void changeSide_byCreator_acceptedParticipant_shouldChangeSide() {
        var debate = buildDebate(1, 10, DebateVisibility.PUBLIC, 10);
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));
        var target = buildParticipant(1, 1, 20, ParticipantSide.FOR, ParticipantRole.PARTICIPANT, ParticipantStatus.ACCEPTED);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.of(target));
        when(participantRepository.save(any())).thenReturn(target);
        when(debateMapper.toParticipantResponse(any())).thenReturn(
                new ParticipantResponse(1, 20, null, null, null, "AGAINST", "PARTICIPANT", "ACCEPTED", null)
        );

        participantService.changeSide(1, 20, 10, ParticipantSide.AGAINST);

        assertThat(target.getSide()).isEqualTo(ParticipantSide.AGAINST);
    }

    @Test
    void join_debateNotFound_shouldThrowDebateNotFound() {
        when(debateRepository.findByIdAndDeletedFalse(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> participantService.join(99, 20, new ParticipantJoinRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateNotFoundException.class);
    }
}
