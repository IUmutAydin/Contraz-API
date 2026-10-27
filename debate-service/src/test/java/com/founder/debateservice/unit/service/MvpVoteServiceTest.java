package com.founder.debateservice.unit.service;

import com.founder.debateservice.dto.request.debate.MvpVoteRequest;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateOutcome;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.MvpVote;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.entity.debate.VoteStatus;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.event.vote.MvpVoteCastEvent;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.MvpVoteRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.vote.MvpVoteService;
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
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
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
    @Mock private DebateParticipantRepository participantRepository;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private DebateRepository debateRepository;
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
        when(mvpVoteRepository.findByDebateIdAndVoterIdForUpdate(1, 10)).thenReturn(Optional.empty());
        when(eventMapper.toMvpVoteCastEvent(any(MvpVote.class), isNull())).thenReturn(event);

        service.castVote(1, 10, new MvpVoteRequest(20));

        var captor = ArgumentCaptor.forClass(MvpVote.class);
        verify(mvpVoteRepository).save(captor.capture());
        assertThat(captor.getValue().getDebate()).isEqualTo(debate);
        assertThat(captor.getValue().getVoterId()).isEqualTo(10);
        assertThat(captor.getValue().getCandidateId()).isEqualTo(20);
        verify(outboxHelper).saveOutbox("1", "debate", EventType.MVP_VOTE_CAST, event);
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
        when(mvpVoteRepository.findByDebateIdAndVoterIdForUpdate(1, 10)).thenReturn(Optional.of(existingVote));
        when(eventMapper.toMvpVoteCastEvent(existingVote, 20)).thenReturn(event);

        service.castVote(1, 10, new MvpVoteRequest(30));

        assertThat(existingVote.getCandidateId()).isEqualTo(30);
        verify(mvpVoteRepository).save(existingVote);
        verify(outboxHelper).saveOutbox("1", "debate", EventType.MVP_VOTE_CAST, event);
    }

    @Test
    void castVote_sameCandidate_shouldNotPublishDuplicateEvent() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        var candidate = participant(1, 20, ParticipantStatus.ACCEPTED);
        var existingVote = MvpVote.builder().id(1).debate(debate).voterId(10).candidateId(20).build();
        stubValidVote(debate, voter, candidate);
        when(mvpVoteRepository.findByDebateIdAndVoterIdForUpdate(1, 10)).thenReturn(Optional.of(existingVote));

        service.castVote(1, 10, new MvpVoteRequest(20));

        verify(mvpVoteRepository, never()).save(any());
        verifyNoInteractions(eventMapper, outboxHelper);
    }

    @Test
    void castVote_selfCandidate_shouldRejectVote() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        when(helper.requireAcceptedParticipant(1, 10)).thenReturn(voter);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(10)))
                .isInstanceOf(VoteException.class);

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
                .isInstanceOf(VoteException.class);

        verify(mvpVoteRepository, never()).save(any());
    }

    @Test
    void castVote_candidateNotFound_shouldRejectMvpVote() {
        var debate = liveDebate(1);
        var voter = participant(1, 10, ParticipantStatus.ACCEPTED);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        when(helper.requireAcceptedParticipant(1, 10)).thenReturn(voter);
        when(participantRepository.findByDebateIdAndUserId(1, 20)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(VoteException.class);

        verify(mvpVoteRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyString(), eq("debate"), any(), any());
    }

    @Test
    void castVote_debateNotFound_shouldRejectVote() {
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.castVote(99, 10, new MvpVoteRequest(20)))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(participantRepository, mvpVoteRepository, outboxHelper);
    }

    @Test
    void castVote_notLiveDebate_shouldRejectVote() {
        var debate = liveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(DebateException.class);

        verifyNoInteractions(participantRepository, mvpVoteRepository, outboxHelper);
    }

    @Test
    void castVote_votingNotOpen_shouldRejectVote() {
        var debate = liveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        doThrow(new VoteException(VOTING_NOT_OPEN)).when(helper).checkVoteOpen(debate);

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(VoteException.class);

        verifyNoInteractions(participantRepository, mvpVoteRepository, outboxHelper);
    }

    @Test
    void castVote_voterNotAccepted_shouldRejectVote() {
        var debate = liveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        when(helper.requireAcceptedParticipant(1, 10)).thenThrow(new ParticipantException(PARTICIPATION_REQUIRED));

        assertThatThrownBy(() -> service.castVote(1, 10, new MvpVoteRequest(20)))
                .isInstanceOf(ParticipantException.class);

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
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(debate.getId())).thenReturn(Optional.of(debate));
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
