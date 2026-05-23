package com.founder.debateapp.unit.service;

import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.entity.debate.VoteStatus;
import com.founder.debateapp.exception.error.debate.AlreadyParticipantException;
import com.founder.debateapp.exception.error.debate.DebateFullException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.exception.error.debate.InvalidDebateStatusException;
import com.founder.debateapp.exception.error.debate.NotCreatorException;
import com.founder.debateapp.exception.error.debate.NotCreatorOrModeratorException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.exception.error.debate.OnlyObserverCanVoteException;
import com.founder.debateapp.exception.error.debate.VotingNotOpenException;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateServiceHelperTest {

    @Mock
    private DebateRepository debateRepository;

    @Mock
    private DebateParticipantRepository participantRepository;

    @InjectMocks
    private DebateServiceHelper helper;

    @Test
    void findActiveById_found_shouldReturnDebate() {
        var debate = Debate.builder().id(1).creatorId(10).build();
        when(debateRepository.findByIdAndDeletedFalse(1)).thenReturn(Optional.of(debate));

        var result = helper.findActiveById(1);

        assertThat(result).isEqualTo(debate);
    }

    @Test
    void findActiveById_notFound_shouldThrow() {
        when(debateRepository.findByIdAndDeletedFalse(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> helper.findActiveById(99))
                .isInstanceOf(DebateNotFoundException.class);
    }

    @Test
    void checkOwnership_owner_shouldPass() {
        var debate = Debate.builder().id(1).creatorId(10).build();

        helper.checkOwnership(debate, 10);
    }

    @Test
    void checkOwnership_notOwner_shouldThrow() {
        var debate = Debate.builder().id(1).creatorId(10).build();

        assertThatThrownBy(() -> helper.checkOwnership(debate, 99))
                .isInstanceOf(NotCreatorException.class);
    }

    @Test
    void checkCreatorOrModerator_creator_shouldPass() {
        var debate = Debate.builder().id(1).creatorId(10).build();

        helper.checkCreatorOrModerator(debate, 10);
    }

    @Test
    void checkCreatorOrModerator_moderator_shouldPass() {
        var debate = Debate.builder().id(1).creatorId(10).build();
        var participant = DebateParticipant.builder().id(5).userId(20).role(ParticipantRole.MODERATOR).build();
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(1, 20, List.of(ParticipantRole.CREATOR, ParticipantRole.MODERATOR)))
                .thenReturn(Optional.of(participant));

        helper.checkCreatorOrModerator(debate, 20);
    }

    @Test
    void checkCreatorOrModerator_notCreatorOrModerator_shouldThrow() {
        var debate = Debate.builder().id(1).creatorId(10).build();
        when(participantRepository.findByDebateIdAndUserIdAndRoleIn(1, 99, List.of(ParticipantRole.CREATOR, ParticipantRole.MODERATOR)))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> helper.checkCreatorOrModerator(debate, 99))
                .isInstanceOf(NotCreatorOrModeratorException.class);
    }

    @Test
    void checkUpdatableStatus_draft_shouldPass() {
        var debate = Debate.builder().id(1).status(DebateStatus.DRAFT).build();

        helper.checkUpdatableStatus(debate);
    }

    @Test
    void checkUpdatableStatus_scheduled_shouldPass() {
        var debate = Debate.builder().id(1).status(DebateStatus.SCHEDULED).build();

        helper.checkUpdatableStatus(debate);
    }

    @Test
    void checkUpdatableStatus_live_shouldThrow() {
        var debate = Debate.builder().id(1).status(DebateStatus.LIVE).build();

        assertThatThrownBy(() -> helper.checkUpdatableStatus(debate))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void checkUpdatableStatus_completed_shouldThrow() {
        var debate = Debate.builder().id(1).status(DebateStatus.COMPLETED).build();

        assertThatThrownBy(() -> helper.checkUpdatableStatus(debate))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void checkJoinableStatus_live_shouldPass() {
        var debate = Debate.builder().id(1).status(DebateStatus.LIVE).build();

        helper.checkJoinableStatus(debate);
    }

    @Test
    void checkJoinableStatus_completed_shouldThrow() {
        var debate = Debate.builder().id(1).status(DebateStatus.COMPLETED).build();

        assertThatThrownBy(() -> helper.checkJoinableStatus(debate))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void checkCapacity_notFull_shouldPass() {
        var debate = Debate.builder().id(1).maxParticipants(4).build();
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(2L);

        helper.checkCapacity(debate);
    }

    @Test
    void checkCapacity_nullMaxParticipants_shouldPass() {
        var debate = Debate.builder().id(1).maxParticipants(null).build();

        helper.checkCapacity(debate);
    }

    @Test
    void checkCapacity_full_shouldThrow() {
        var debate = Debate.builder().id(1).maxParticipants(2).build();
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(2L);

        assertThatThrownBy(() -> helper.checkCapacity(debate))
                .isInstanceOf(DebateFullException.class);
    }

    @Test
    void checkCapacity_edgeJustBelow_shouldPass() {
        var debate = Debate.builder().id(1).maxParticipants(2).build();
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(1L);

        helper.checkCapacity(debate);
    }

    @Test
    void checkNotActiveParticipant_newUser_shouldPass() {
        List<ParticipantStatus> activeStatuses = List.of(
                ParticipantStatus.INVITED, ParticipantStatus.ACCEPTED, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(1, 20, activeStatuses))
                .thenReturn(false);

        helper.checkNotActiveParticipant(1, 20);
    }

    @Test
    void checkNotActiveParticipant_existing_shouldThrow() {
        List<ParticipantStatus> activeStatuses = List.of(
                ParticipantStatus.INVITED, ParticipantStatus.ACCEPTED, ParticipantStatus.JOIN_REQUESTED);
        when(participantRepository.existsByDebateIdAndUserIdAndStatusIn(1, 20, activeStatuses))
                .thenReturn(true);

        assertThatThrownBy(() -> helper.checkNotActiveParticipant(1, 20))
                .isInstanceOf(AlreadyParticipantException.class);
    }

    @Test
    void checkLiveStatus_live_shouldPass() {
        var debate = Debate.builder().id(1).status(DebateStatus.LIVE).build();

        helper.checkLiveStatus(debate);
    }

    @Test
    void checkLiveStatus_draft_shouldThrow() {
        var debate = Debate.builder().id(1).status(DebateStatus.DRAFT).build();

        assertThatThrownBy(() -> helper.checkLiveStatus(debate))
                .isInstanceOf(DebateNotLiveException.class);
    }

    @Test
    void checkVoteOpen_open_shouldPass() {
        var debate = Debate.builder().id(1).voteStatus(VoteStatus.OPEN).build();

        helper.checkVoteOpen(debate);
    }

    @Test
    void checkVoteOpen_closed_shouldThrow() {
        var debate = Debate.builder().id(1).voteStatus(VoteStatus.CLOSED).build();

        assertThatThrownBy(() -> helper.checkVoteOpen(debate))
                .isInstanceOf(VotingNotOpenException.class);
    }

    @Test
    void checkVoteOpen_completed_shouldThrow() {
        var debate = Debate.builder().id(1).voteStatus(VoteStatus.COMPLETED).build();

        assertThatThrownBy(() -> helper.checkVoteOpen(debate))
                .isInstanceOf(VotingNotOpenException.class);
    }

    @Test
    void requireAcceptedObserver_valid_shouldReturnParticipant() {
        var participant = DebateParticipant.builder()
                .id(5).userId(20).side(ParticipantSide.OBSERVER)
                .status(ParticipantStatus.ACCEPTED).build();
        when(participantRepository.findByDebateIdAndUserId(1, 20))
                .thenReturn(Optional.of(participant));

        var result = helper.requireAcceptedObserver(1, 20);

        assertThat(result).isEqualTo(participant);
    }

    @Test
    void requireAcceptedObserver_notParticipant_shouldThrow() {
        when(participantRepository.findByDebateIdAndUserId(1, 99))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> helper.requireAcceptedObserver(1, 99))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void requireAcceptedObserver_notAccepted_shouldThrow() {
        var participant = DebateParticipant.builder()
                .id(5).userId(20).side(ParticipantSide.OBSERVER)
                .status(ParticipantStatus.INVITED).build();
        when(participantRepository.findByDebateIdAndUserId(1, 20))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.requireAcceptedObserver(1, 20))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void requireAcceptedObserver_notObserver_shouldThrow() {
        var participant = DebateParticipant.builder()
                .id(5).userId(20).side(ParticipantSide.FOR)
                .status(ParticipantStatus.ACCEPTED).build();
        when(participantRepository.findByDebateIdAndUserId(1, 20))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.requireAcceptedObserver(1, 20))
                .isInstanceOf(OnlyObserverCanVoteException.class);
    }
}
