package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.MvpVoteRequest;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateOutcome;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.MvpVote;
import com.founder.debateapp.entity.debate.MvpVoteResult;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.entity.debate.VoteStatus;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.event.vote.MvpVoteCastEvent;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.vote.MvpCandidateNotEligibleException;
import com.founder.debateapp.exception.error.vote.SelfVoteNotAllowedException;
import com.founder.debateapp.exception.error.participant.NotParticipantException;
import com.founder.debateapp.exception.error.vote.VotingTypeConflictException;
import com.founder.debateapp.exception.error.vote.VotingNotOpenException;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import com.founder.debateapp.mapper.event.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.MvpVoteRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.core.vote.MvpVoteService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MvpVoteServiceTest {

    @Mock private MvpVoteRepository mvpVoteRepository;
    @Mock private VoteRepository voteRepository;
    @Mock private DebateParticipantRepository participantRepository;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private DebateServiceHelper helper;

    @InjectMocks private MvpVoteService service;

    @Test
    void castVote_acceptedParticipant_shouldCreateVoteAndOutboxEvent() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        var candidate = participant(1, 20, ParticipantStatus.ACCEPTED);
        var event = new MvpVoteCastEvent(1, 1, 10, 20, null);
        stubValidVote(debate, voter, candidate);
        when(mvpVoteRepository.findByDebateIdAndVoterId(1, 10)).thenReturn(Optional.empty());
        when(eventMapper.toMvpVoteCastEvent(any(MvpVote.class), isNull())).thenReturn(event);

        service.castVote(1, 10, new MvpVoteRequest(20));

        var captor = ArgumentCaptor.forClass(MvpVote.class);
        verify(mvpVoteRepository).save(captor.capture());
        assertThat(captor.getValue().getDebate()).isEqualTo(debate);
        assertThat(captor.getValue().getVoterId()).isEqualTo(10);
        assertThat(captor.getValue().getCandidateId()).isEqualTo(20);
        verify(outboxHelper).saveOutbox(1, EventType.MVP_VOTE_CAST, event);
    }

    @Test
    void castVote_changedCandidate_shouldUpdateVoteAndPublishPreviousCandidate() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        var candidate = participant(1, 30, ParticipantStatus.ACCEPTED);
        var existingVote = MvpVote.builder()
                .id(1)
                .debate(debate)
                .voterId(10)
                .candidateId(20)
                .build();
        var event = new MvpVoteCastEvent(1, 1, 10, 30, 20);
        stubValidVote(debate, voter, candidate);
        when(mvpVoteRepository.findByDebateIdAndVoterId(1, 10)).thenReturn(Optional.of(existingVote));
        when(eventMapper.toMvpVoteCastEvent(existingVote, 20)).thenReturn(event);

        service.castVote(1, 10, new MvpVoteRequest(30));

        assertThat(existingVote.getCandidateId()).isEqualTo(30);
        verify(mvpVoteRepository).save(existingVote);
        verify(outboxHelper).saveOutbox(1, EventType.MVP_VOTE_CAST, event);
    }

    @Test
    void castVote_selfCandidate_shouldRejectVote() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(helper.requireAcceptedParticipant(1, 10)).thenReturn(voter);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(10)))
                .isInstanceOf(SelfVoteNotAllowedException.class);

        verify(participantRepository, never()).findByDebateIdAndUserId(anyInt(), anyInt());
        verify(mvpVoteRepository, never()).save(any());
    }

    @Test
    void castVote_nonAcceptedCandidate_shouldRejectVote() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        var candidate = participant(1, 20, ParticipantStatus.INVITED);
        stubValidVote(debate, voter, candidate);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(MvpCandidateNotEligibleException.class);

        verify(mvpVoteRepository, never()).save(any());
    }

    @Test
    void castVote_teamVoteExists_shouldRejectMvpVote() {
        var debate = liveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.existsByDebateId(1)).thenReturn(true);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(VotingTypeConflictException.class);

        verify(helper, never()).requireAcceptedParticipant(anyInt(), anyInt());
        verify(mvpVoteRepository, never()).save(any());
    }

    @Test
    void castVote_candidateNotFound_shouldRejectMvpVote() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.existsByDebateId(1)).thenReturn(false);
        when(helper.requireAcceptedParticipant(1, 10)).thenReturn(voter);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(MvpCandidateNotEligibleException.class);

        verify(mvpVoteRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyInt(), any(), any());
    }

    @Test
    void castVote_debateNotFound_shouldRejectVote() {
        when(helper.findActiveById(99)).thenThrow(new DebateNotFoundException());

        assertThatThrownBy(() -> service.castVote(99, 10, new MvpVoteRequest(20)))
                .isInstanceOf(DebateNotFoundException.class);

        verifyNoInteractions(voteRepository, participantRepository, mvpVoteRepository, outboxHelper);
    }

    @Test
    void castVote_notLiveDebate_shouldRejectVote() {
        var debate = liveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateNotLiveException()).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(DebateNotLiveException.class);

        verifyNoInteractions(voteRepository, participantRepository, mvpVoteRepository, outboxHelper);
    }

    @Test
    void castVote_votingNotOpen_shouldRejectVote() {
        var debate = liveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new VotingNotOpenException()).when(helper).checkVoteOpen(debate);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(VotingNotOpenException.class);

        verifyNoInteractions(voteRepository, participantRepository, mvpVoteRepository, outboxHelper);
    }

    @Test
    void castVote_voterNotAccepted_shouldRejectVote() {
        var debate = liveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(voteRepository.existsByDebateId(1)).thenReturn(false);
        when(helper.requireAcceptedParticipant(1, 10)).thenThrow(new NotParticipantException());

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(NotParticipantException.class);

        verify(participantRepository, never()).findByDebateIdAndUserId(anyInt(), anyInt());
        verify(mvpVoteRepository, never()).save(any());
    }

    @Test
    void getResults_withOutcome_shouldReturnPersistedResults() {
        var results = List.of(MvpVoteResult.builder().userId(20).voteCount(4).build());
        var outcome = DebateOutcome.builder().mvpVotes(results).build();
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(outcome));

        var actual = service.getResults(1);

        assertThat(actual).isSameAs(results);
    }

    @Test
    void getResults_withoutOutcome_shouldReturnEmptyList() {
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.empty());

        assertThat(service.getResults(1)).isEmpty();
    }

    @Test
    void getResults_withNullMvpVotes_shouldReturnEmptyList() {
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(DebateOutcome.builder().build()));

        assertThat(service.getResults(1)).isEmpty();
    }

    private void stubValidVote(Debate debate, DebateParticipant voter, DebateParticipant candidate) {
        when(helper.findActiveById(debate.getId())).thenReturn(debate);
        when(voteRepository.existsByDebateId(debate.getId())).thenReturn(false);
        when(helper.requireAcceptedParticipant(debate.getId(), voter.getUserId())).thenReturn(voter);
        when(participantRepository.findByDebateIdAndUserId(debate.getId(), candidate.getUserId()))
                .thenReturn(Optional.of(candidate));
    }

    private Debate liveDebate(Integer id) {
        return Debate.builder()
                .id(id)
                .status(DebateStatus.LIVE)
                .voteStatus(VoteStatus.OPEN)
                .build();
    }

    private DebateParticipant participant(Integer debateId, Integer userId, ParticipantStatus status) {
        return DebateParticipant.builder()
                .debate(liveDebate(debateId))
                .userId(userId)
                .side(ParticipantSide.FOR)
                .status(status)
                .build();
    }
}
