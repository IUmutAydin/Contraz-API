package com.founder.debateservice.unit.service;

import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.entity.debate.VoteStatus;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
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
                .isInstanceOf(DebateException.class);
    }

    @Test
    void isLive_liveDebate_shouldReturnTrue() {
        when(debateRepository.findByIdAndDeletedFalse(1))
                .thenReturn(Optional.of(Debate.builder().status(DebateStatus.LIVE).build()));

        assertThat(helper.isLive(1)).isTrue();
    }

    @Test
    void isLive_terminalDebate_shouldReturnFalse() {
        when(debateRepository.findByIdAndDeletedFalse(1))
                .thenReturn(Optional.of(Debate.builder().status(DebateStatus.COMPLETED).build()));

        assertThat(helper.isLive(1)).isFalse();
    }

    @Test
    void isLive_missingDebate_shouldReturnFalse() {
        when(debateRepository.findByIdAndDeletedFalse(99)).thenReturn(Optional.empty());

        assertThat(helper.isLive(99)).isFalse();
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
                .isInstanceOf(DebateException.class);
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
                .isInstanceOf(DebateException.class);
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
                .isInstanceOf(DebateException.class);
    }

    @Test
    void checkUpdatableStatus_completed_shouldThrow() {
        var debate = Debate.builder().id(1).status(DebateStatus.COMPLETED).build();

        assertThatThrownBy(() -> helper.checkUpdatableStatus(debate))
                .isInstanceOf(DebateException.class);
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
                .isInstanceOf(DebateException.class);
    }

    @Test
    void findActiveByIdForUpdate_found_shouldReturnDebate() {
        var debate = Debate.builder().id(1).creatorId(10).build();
        when(debateRepository.findByIdAndDeletedFalseForUpdate(1)).thenReturn(Optional.of(debate));

        var result = helper.findActiveByIdForUpdate(1);

        assertThat(result).isEqualTo(debate);
    }

    @Test
    void findActiveByIdForUpdate_notFound_shouldThrow() {
        when(debateRepository.findByIdAndDeletedFalseForUpdate(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> helper.findActiveByIdForUpdate(99))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void checkRoomCapacity_notFull_shouldPass() {
        var debate = Debate.builder().id(1).maxParticipants(200).build();
        when(participantRepository.countByDebateIdAndStatus(1, ParticipantStatus.ACCEPTED)).thenReturn(199L);

        helper.checkRoomCapacity(debate);
    }

    @Test
    void checkRoomCapacity_full_shouldThrow() {
        var debate = Debate.builder().id(1).maxParticipants(200).build();
        when(participantRepository.countByDebateIdAndStatus(1, ParticipantStatus.ACCEPTED)).thenReturn(200L);

        assertThatThrownBy(() -> helper.checkRoomCapacity(debate))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void checkRoomCapacity_countsEveryAcceptedParticipant() {
        var debate = Debate.builder().id(1).maxParticipants(3).build();
        when(participantRepository.countByDebateIdAndStatus(1, ParticipantStatus.ACCEPTED)).thenReturn(3L);

        assertThatThrownBy(() -> helper.checkRoomCapacity(debate))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void checkDebaterCapacity_notFull_shouldPass() {
        var debate = Debate.builder().id(1).maxDebaters(20).build();
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(19L);

        helper.checkDebaterCapacity(debate);
    }

    @Test
    void checkDebaterCapacity_full_shouldThrow() {
        var debate = Debate.builder().id(1).maxDebaters(20).build();
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(20L);

        assertThatThrownBy(() -> helper.checkDebaterCapacity(debate))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void checkDebaterCapacity_observersDoNotConsumeDebaterSlots() {
        var debate = Debate.builder().id(1).maxDebaters(20).build();
        when(participantRepository.countAcceptedByDebateIdAndSideNot(1, ParticipantSide.OBSERVER)).thenReturn(0L);

        helper.checkDebaterCapacity(debate);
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
                .isInstanceOf(DebateException.class);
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
                .isInstanceOf(VoteException.class);
    }

    @Test
    void checkVoteOpen_completed_shouldThrow() {
        var debate = Debate.builder().id(1).voteStatus(VoteStatus.COMPLETED).build();

        assertThatThrownBy(() -> helper.checkVoteOpen(debate))
                .isInstanceOf(VoteException.class);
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
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void requireAcceptedObserver_notAccepted_shouldThrow() {
        var participant = DebateParticipant.builder()
                .id(5).userId(20).side(ParticipantSide.OBSERVER)
                .status(ParticipantStatus.INVITED).build();
        when(participantRepository.findByDebateIdAndUserId(1, 20))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.requireAcceptedObserver(1, 20))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void requireAcceptedObserver_notObserver_shouldThrow() {
        var participant = DebateParticipant.builder()
                .id(5).userId(20).side(ParticipantSide.FOR)
                .status(ParticipantStatus.ACCEPTED).build();
        when(participantRepository.findByDebateIdAndUserId(1, 20))
                .thenReturn(Optional.of(participant));

        assertThatThrownBy(() -> helper.requireAcceptedObserver(1, 20))
                .isInstanceOf(VoteException.class);
    }
}
