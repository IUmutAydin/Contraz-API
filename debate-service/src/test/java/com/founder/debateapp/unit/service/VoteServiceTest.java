package com.founder.debateapp.unit.service;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.exception.error.debate.InvalidDebateStatusException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.participant.NotParticipantException;
import com.founder.debateapp.exception.error.vote.OnlyObserverCanVoteException;
import com.founder.debateapp.exception.error.vote.VotingNotOpenException;
import com.founder.debateapp.exception.error.vote.VotingTypeConflictException;
import com.founder.debateapp.mapper.event.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.MvpVoteRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import com.founder.debateapp.service.redis.DebateMvpVoteCacheService;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VoteServiceTest {

    @Mock private VoteRepository voteRepository;
    @Mock private DebateRepository debateRepository;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private EventMapper eventMapper;
    @Mock private OutboxHelper outboxHelper;
    @Mock private DebateServiceHelper helper;
    @Mock private MvpVoteRepository mvpVoteRepository;
    @Mock private DebateMvpVoteCacheService mvpVoteCacheService;
    @Mock private DebateVoteCacheService voteCacheService;

    @InjectMocks private VoteService voteService;

    private Debate buildLiveDebate(Integer id) {
        return Debate.builder().id(id).creatorId(1).title("Debate")
                .status(DebateStatus.LIVE).voteStatus(VoteStatus.OPEN)
                .visibility(DebateVisibility.PUBLIC).build();
    }

    private Debate buildLiveDebateVoteClosed(Integer id) {
        return Debate.builder().id(id).creatorId(1).title("Debate")
                .status(DebateStatus.LIVE).voteStatus(VoteStatus.CLOSED)
                .visibility(DebateVisibility.PUBLIC).build();
    }

    private DebateParticipant buildObserver(Integer debateId, Integer userId, ParticipantStatus status) {
        return DebateParticipant.builder()
                .id(1).debate(Debate.builder().id(debateId).title("d").build())
                .userId(userId).side(ParticipantSide.OBSERVER)
                .role(ParticipantRole.PARTICIPANT).status(status).build();
    }

    @Test
    void castVote_observerFirstVote_shouldCreateVote() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildObserver(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(participant);
        when(voteRepository.findByDebateIdAndVoterId(1, 10)).thenReturn(Optional.empty());
        when(voteRepository.save(any())).thenAnswer(inv -> {
            var v = inv.getArgument(0, Vote.class);
            ReflectionTestUtils.setField(v, "id", 1);
            return v;
        });
        when(eventMapper.toVoteCastEvent(any(Vote.class))).thenReturn(mock(com.founder.debateapp.event.vote.VoteCastEvent.class));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR));

        verify(voteRepository).save(any(Vote.class));
        verify(outboxHelper).saveOutbox(anyInt(), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_CAST), any());
    }

    @Test
    void castVote_changeVote_shouldUpdateSide() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        var participant = buildObserver(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(participant);
        var existingVote = Vote.builder().id(1).debate(debate).voterId(10).side(ParticipantSide.FOR).build();
        when(voteRepository.findByDebateIdAndVoterId(1, 10)).thenReturn(Optional.of(existingVote));
        when(voteRepository.save(any())).thenReturn(existingVote);
        when(eventMapper.toVoteCastEvent(any(Vote.class), eq("FOR"))).thenReturn(mock(com.founder.debateapp.event.vote.VoteCastEvent.class));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.AGAINST));

        assertThat(existingVote.getSide()).isEqualTo(ParticipantSide.AGAINST);
        verify(voteRepository).save(existingVote);
    }

    @Test
    void castVote_notLiveDebate_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateNotLiveException()).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateNotLiveException.class);

        verify(voteRepository, never()).save(any());
    }

    @Test
    void castVote_votingNotOpen_shouldThrowVotingNotOpen() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new VotingNotOpenException()).when(helper).checkVoteOpen(debate);

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(VotingNotOpenException.class);

        verify(voteRepository, never()).save(any());
    }

    @Test
    void castVote_debateNotFound_shouldThrowDebateNotFound() {
        when(helper.findActiveById(99)).thenThrow(new DebateNotFoundException());

        assertThatThrownBy(() -> voteService.castVote(99, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateNotFoundException.class);
    }

    @Test
    void castVote_notParticipant_shouldThrowNotParticipant() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(helper.requireAcceptedObserver(1, 10)).thenThrow(new NotParticipantException());

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(NotParticipantException.class);
    }

    @Test
    void castVote_nonObserver_shouldThrowOnlyObserverCanVote() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(helper.requireAcceptedObserver(1, 10)).thenThrow(new OnlyObserverCanVoteException());

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(OnlyObserverCanVoteException.class);
    }

    @Test
    void castVote_mvpVoteExists_shouldThrowVotingTypeConflict() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(mvpVoteRepository.existsByDebateId(1)).thenReturn(true);

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(VotingTypeConflictException.class);

        verify(helper, never()).requireAcceptedObserver(anyInt(), anyInt());
        verify(voteRepository, never()).save(any());
        verify(outboxHelper, never()).saveOutbox(anyInt(), any(), any());
    }

    @Test
    void openVote_liveDebate_shouldOpenVoting() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(anyInt(), any())).thenReturn(1);

        voteService.openVote(1, 1, null);

        verify(outboxHelper).saveOutbox(eq(1), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_OPENED), any());
    }

    @Test
    void openVote_alreadyOpen_shouldThrowInvalidStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(anyInt(), any())).thenReturn(0);

        assertThatThrownBy(() -> voteService.openVote(1, 1, null))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void openVote_completedVote_shouldThrowInvalidStatus() {
        var debate = Debate.builder().id(1).creatorId(1).title("Debate")
                .status(DebateStatus.LIVE).voteStatus(VoteStatus.COMPLETED)
                .visibility(DebateVisibility.PUBLIC).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(anyInt(), any())).thenReturn(0);

        assertThatThrownBy(() -> voteService.openVote(1, 1, null))
                .isInstanceOf(InvalidDebateStatusException.class);
    }

    @Test
    void openVote_notLive_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateNotLiveException()).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.openVote(1, 1, null))
                .isInstanceOf(DebateNotLiveException.class);
    }

    @Test
    void closeVote_openVoting_shouldCloseAndCreateOutcome() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(5).againstVotes(3).totalVotes(8).build());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateapp.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getWinningSide()).isEqualTo(ParticipantSide.FOR);
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.WINNER);
        assertThat(outcomeCaptor.getValue().getForVotes()).isEqualTo(5);
        assertThat(outcomeCaptor.getValue().getAgainstVotes()).isEqualTo(3);
        verify(voteCacheService).getCachedVoteCounts(1);
        verify(outboxHelper).saveOutbox(eq(1), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_CLOSED), any());
    }

    @Test
    void closeVote_drawVotes_shouldCreateDrawOutcome() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(4).againstVotes(4).totalVotes(8).build());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateapp.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.DRAW);
        assertThat(outcomeCaptor.getValue().getWinningSide()).isNull();
        verify(outboxHelper).saveOutbox(eq(1), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_CLOSED), any());
    }

    @Test
    void closeVote_noVotes_shouldCreateNoContestOutcome() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(null);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateapp.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.NO_CONTEST);
        verify(outboxHelper).saveOutbox(eq(1), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_CLOSED), any());
        verify(mvpVoteCacheService, never()).getCachedMvpVotes(anyInt());
    }

    @Test
    void closeVote_withMvpResults_shouldKeepTeamOutcomeIndependent() {
        var debate = buildLiveDebate(1);
        var mvpResults = List.of(MvpVoteResult.builder().userId(20).voteCount(10).build());
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(mvpVoteRepository.existsByDebateId(1)).thenReturn(true);
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(mvpResults);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(4).againstVotes(2).totalVotes(6).build());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateapp.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        var outcome = outcomeCaptor.getValue();
        assertThat(outcome.getResultType()).isEqualTo(ResultType.WINNER);
        assertThat(outcome.getTotalVotesCast()).isEqualTo(6);
        assertThat(outcome.getForVotes()).isEqualTo(4);
        assertThat(outcome.getAgainstVotes()).isEqualTo(2);
        assertThat(outcome.getMvpVotes()).isSameAs(mvpResults);
    }

    @Test
    void closeVote_alreadyClosed_shouldThrowInvalidStatus() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(0);

        assertThatThrownBy(() -> voteService.closeVote(1, 1))
                .isInstanceOf(InvalidDebateStatusException.class);

        verify(voteCacheService, never()).getCachedVoteCounts(anyInt());
        verify(outcomeRepository, never()).save(any());
    }

    @Test
    void closeVote_withMissingMvpCache_shouldPersistEmptyMvpResults() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(null);
        when(mvpVoteRepository.existsByDebateId(1)).thenReturn(true);
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(null);

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getMvpVotes()).isEmpty();
    }

    @Test
    void closeVote_notLive_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateNotLiveException()).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.closeVote(1, 1))
                .isInstanceOf(DebateNotLiveException.class);
    }

    @Test
    void openVote_withDuration_setsVoteEndsAt() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(eq(1), argThat(endsAt -> endsAt != null))).thenReturn(1);

        voteService.openVote(1, 1, 60);

        verify(debateRepository).openVoteIfValid(eq(1), argThat(endsAt -> endsAt != null));
        var captor = ArgumentCaptor.forClass(com.founder.debateapp.event.vote.VoteOpenedEvent.class);
        verify(outboxHelper).saveOutbox(eq(1), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_OPENED), captor.capture());
        assertThat(captor.getValue().voteEndsAt()).isNotNull();
    }

    @Test
    void openVote_withoutDuration_setsNullVoteEndsAt() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(eq(1), isNull())).thenReturn(1);

        voteService.openVote(1, 1, null);

        verify(debateRepository).openVoteIfValid(eq(1), isNull());
        var captor = ArgumentCaptor.forClass(com.founder.debateapp.event.vote.VoteOpenedEvent.class);
        verify(outboxHelper).saveOutbox(eq(1), eq(com.founder.debateapp.entity.outbox.EventType.VOTE_OPENED), captor.capture());
        assertThat(captor.getValue().voteEndsAt()).isNull();
    }

}
