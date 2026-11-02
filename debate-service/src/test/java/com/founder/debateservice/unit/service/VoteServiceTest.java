package com.founder.debateservice.unit.service;

import com.founder.debateservice.dto.request.debate.VoteRequest;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.mapper.vote.MvpVoteMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.MvpVoteRepository;
import com.founder.debateservice.repository.debate.MvpVoteRepository.CandidateVoteCount;
import com.founder.debateservice.repository.debate.VoteRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.vote.VoteService;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;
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
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private MvpVoteMapper mvpVoteMapper;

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

    private CandidateVoteCount candidateCount(Integer candidateId, long voteCount) {
        return new CandidateVoteCount() {
            @Override
            public Integer getCandidateId() {
                return candidateId;
            }

            @Override
            public long getVoteCount() {
                return voteCount;
            }
        };
    }

    @Test
    void castVote_observerFirstVote_shouldCreateVote() {
        var debate = buildLiveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        var participant = buildObserver(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(participant);
        when(voteRepository.findByDebateIdAndVoterIdForUpdate(1, 10)).thenReturn(Optional.empty());
        when(voteRepository.save(any())).thenAnswer(inv -> {
            var v = inv.getArgument(0, Vote.class);
            ReflectionTestUtils.setField(v, "id", 1);
            return v;
        });
        when(eventMapper.toVoteCastEvent(any(Vote.class))).thenReturn(mock(com.founder.debateservice.event.vote.VoteCastEvent.class));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR));

        verify(voteRepository).save(any(Vote.class));
        verify(outboxHelper).saveOutbox(anyString(), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_CAST), any());
    }

    @Test
    void castVote_changeVote_shouldUpdateSide() {
        var debate = buildLiveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        var participant = buildObserver(1, 10, ParticipantStatus.ACCEPTED);
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(participant);
        var existingVote = Vote.builder().id(1).debate(debate).voterId(10).side(ParticipantSide.FOR).build();
        when(voteRepository.findByDebateIdAndVoterIdForUpdate(1, 10)).thenReturn(Optional.of(existingVote));
        when(voteRepository.save(any())).thenReturn(existingVote);
        when(eventMapper.toVoteCastEvent(any(Vote.class), eq("FOR"))).thenReturn(mock(com.founder.debateservice.event.vote.VoteCastEvent.class));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.AGAINST));

        assertThat(existingVote.getSide()).isEqualTo(ParticipantSide.AGAINST);
        verify(voteRepository).save(existingVote);
    }

    @Test
    void castVote_sameSide_shouldNotPublishDuplicateEvent() {
        var debate = buildLiveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        when(helper.requireAcceptedObserver(1, 10)).thenReturn(buildObserver(1, 10, ParticipantStatus.ACCEPTED));
        var existingVote = Vote.builder().id(1).debate(debate).voterId(10).side(ParticipantSide.FOR).build();
        when(voteRepository.findByDebateIdAndVoterIdForUpdate(1, 10)).thenReturn(Optional.of(existingVote));

        voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR));

        verify(voteRepository, never()).save(any());
        verifyNoInteractions(eventMapper, outboxHelper);
    }

    @Test
    void castVote_notLiveDebate_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateException.class);

        verify(voteRepository, never()).save(any());
    }

    @Test
    void castVote_votingNotOpen_shouldThrowVotingNotOpen() {
        var debate = buildLiveDebateVoteClosed(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        doThrow(new VoteException(VOTING_NOT_OPEN)).when(helper).checkVoteOpen(debate);

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(VoteException.class);

        verify(voteRepository, never()).save(any());
    }

    @Test
    void castVote_debateNotFound_shouldThrowDebateNotFound() {
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> voteService.castVote(99, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void castVote_notParticipant_shouldThrowNotParticipant() {
        var debate = buildLiveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        when(helper.requireAcceptedObserver(1, 10)).thenThrow(new ParticipantException(PARTICIPATION_REQUIRED));

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(ParticipantException.class);
    }

    @Test
    void castVote_nonObserver_shouldThrowOnlyObserverCanVote() {
        var debate = buildLiveDebate(1);
        when(debateRepository.findByIdAndDeletedFalseForVoteCast(1)).thenReturn(Optional.of(debate));
        when(helper.requireAcceptedObserver(1, 10)).thenThrow(new VoteException(OBSERVER_SIDE_REQUIRED));

        assertThatThrownBy(() -> voteService.castVote(1, 10, new VoteRequest(ParticipantSide.FOR)))
                .isInstanceOf(VoteException.class);
    }

    @Test
    void openVote_liveDebate_shouldOpenVoting() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(anyInt(), any())).thenReturn(1);

        voteService.openVote(1, 1, null);

        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_OPENED), any());
    }

    @Test
    void openVote_alreadyOpen_shouldThrowInvalidStatus() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(anyInt(), any())).thenReturn(0);

        assertThatThrownBy(() -> voteService.openVote(1, 1, null))
                .isInstanceOf(VoteException.class);
    }

    @Test
    void openVote_completedVote_shouldThrowInvalidStatus() {
        var debate = Debate.builder().id(1).creatorId(1).title("Debate")
                .status(DebateStatus.LIVE).voteStatus(VoteStatus.COMPLETED)
                .visibility(DebateVisibility.PUBLIC).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(anyInt(), any())).thenReturn(0);

        assertThatThrownBy(() -> voteService.openVote(1, 1, null))
                .isInstanceOf(VoteException.class);
    }

    @Test
    void openVote_notLive_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.openVote(1, 1, null))
                .isInstanceOf(DebateException.class);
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

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateservice.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getWinningSide()).isEqualTo(ParticipantSide.FOR);
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.WINNER);
        assertThat(outcomeCaptor.getValue().getForVotes()).isEqualTo(5);
        assertThat(outcomeCaptor.getValue().getAgainstVotes()).isEqualTo(3);
        verify(voteCacheService).getCachedVoteCounts(1);
        verify(voteRepository, never()).countByDebateIdAndSide(anyInt(), any());
        verify(mvpVoteRepository, never()).countByDebateIdGroupByCandidate(anyInt());
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_CLOSED), any());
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

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateservice.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.DRAW);
        assertThat(outcomeCaptor.getValue().getWinningSide()).isNull();
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_CLOSED), any());
    }

    @Test
    void closeVote_noVotes_shouldCreateNoContestOutcome() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(null);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(0L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(0L);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateservice.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getResultType()).isEqualTo(ResultType.NO_CONTEST);
        verify(voteRepository).countByDebateIdAndSide(1, ParticipantSide.FOR);
        verify(voteRepository).countByDebateIdAndSide(1, ParticipantSide.AGAINST);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_CLOSED), any());
    }

    @Test
    void closeVote_cacheMissing_shouldCountVotesFromDatabase() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(null);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.FOR)).thenReturn(5L);
        when(voteRepository.countByDebateIdAndSide(1, ParticipantSide.AGAINST)).thenReturn(3L);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateservice.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        var outcome = outcomeCaptor.getValue();
        assertThat(outcome.getForVotes()).isEqualTo(5);
        assertThat(outcome.getAgainstVotes()).isEqualTo(3);
        assertThat(outcome.getTotalVotesCast()).isEqualTo(8);
        assertThat(outcome.getWinningSide()).isEqualTo(ParticipantSide.FOR);
        assertThat(outcome.getResultType()).isEqualTo(ResultType.WINNER);
        verify(voteRepository).countByDebateIdAndSide(1, ParticipantSide.FOR);
        verify(voteRepository).countByDebateIdAndSide(1, ParticipantSide.AGAINST);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_CLOSED), any());
    }

    @Test
    void closeVote_withMvpResults_shouldKeepTeamOutcomeIndependent() {
        var debate = buildLiveDebate(1);
        var mvpResults = List.of(MvpVoteResult.builder().userId(20).voteCount(10).build());
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(4).againstVotes(2).totalVotes(6).build());
        when(mvpVoteRepository.existsByDebateId(1)).thenReturn(true);
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(mvpResults);
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(com.founder.debateservice.entity.debate.DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        var outcome = outcomeCaptor.getValue();
        assertThat(outcome.getResultType()).isEqualTo(ResultType.WINNER);
        assertThat(outcome.getTotalVotesCast()).isEqualTo(6);
        assertThat(outcome.getForVotes()).isEqualTo(4);
        assertThat(outcome.getAgainstVotes()).isEqualTo(2);
        assertThat(outcome.getMvpVotes()).isSameAs(mvpResults);
        verify(mvpVoteRepository).existsByDebateId(1);
        verify(mvpVoteRepository, never()).countByDebateIdGroupByCandidate(anyInt());
    }

    @Test
    void closeVote_alreadyClosed_shouldThrowInvalidStatus() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(0);

        assertThatThrownBy(() -> voteService.closeVote(1, 1))
                .isInstanceOf(VoteException.class);

        verify(voteCacheService, never()).getCachedVoteCounts(anyInt());
        verify(outcomeRepository, never()).save(any());
    }

    @Test
    void closeVote_mvpCacheMissing_noDatabaseVotes_shouldPersistEmptyMvpResults() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(mvpVoteRepository.existsByDebateId(1)).thenReturn(true);
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(null);
        when(mvpVoteRepository.countByDebateIdGroupByCandidate(1)).thenReturn(List.of());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        assertThat(outcomeCaptor.getValue().getMvpVotes()).isEmpty();
        verify(userProfileCacheService, never()).getOrLoadBatch(any());
        verify(mvpVoteMapper, never()).toResult(anyInt(), anyLong(), any());
    }

    @Test
    void closeVote_mvpCacheMissing_shouldCountMvpVotesFromDatabase() {
        var debate = buildLiveDebate(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.closeVoteIfValid(1)).thenReturn(1);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(4).againstVotes(2).totalVotes(6).build());
        when(mvpVoteRepository.existsByDebateId(1)).thenReturn(true);
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(null);
        when(mvpVoteRepository.countByDebateIdGroupByCandidate(1)).thenReturn(List.of(
                candidateCount(20, 2L), candidateCount(10, 3L)));
        when(userProfileCacheService.getOrLoadBatch(any())).thenReturn(Map.of());
        when(mvpVoteMapper.toResult(eq(10), eq(3L), isNull()))
                .thenReturn(MvpVoteResult.builder().userId(10).userName("user10").voteCount(3).build());
        when(mvpVoteMapper.toResult(eq(20), eq(2L), isNull()))
                .thenReturn(MvpVoteResult.builder().userId(20).userName("user20").voteCount(2).build());
        when(outcomeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        voteService.closeVote(1, 1);

        var outcomeCaptor = ArgumentCaptor.forClass(DebateOutcome.class);
        verify(outcomeRepository).save(outcomeCaptor.capture());
        var mvpVotes = outcomeCaptor.getValue().getMvpVotes();
        assertThat(mvpVotes).hasSize(2);
        assertThat(mvpVotes.get(0).getUserId()).isEqualTo(10);
        assertThat(mvpVotes.get(0).getVoteCount()).isEqualTo(3);
        assertThat(mvpVotes.get(1).getUserId()).isEqualTo(20);
        assertThat(mvpVotes.get(1).getVoteCount()).isEqualTo(2);
        verify(userProfileCacheService).getOrLoadBatch(argThat(ids ->
                ids.size() == 2 && ids.containsAll(List.of(10, 20))));
    }

    @Test
    void closeVote_notLive_shouldThrowDebateNotLive() {
        var debate = Debate.builder().id(1).creatorId(1).title("d")
                .status(DebateStatus.DRAFT).build();
        when(helper.findActiveById(1)).thenReturn(debate);
        doThrow(new DebateException(DEBATE_NOT_LIVE)).when(helper).checkLiveStatus(debate);

        assertThatThrownBy(() -> voteService.closeVote(1, 1))
                .isInstanceOf(DebateException.class);
    }

    @Test
    void openVote_withDuration_setsVoteEndsAt() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(eq(1), argThat(endsAt -> endsAt != null))).thenReturn(1);

        voteService.openVote(1, 1, 60);

        verify(debateRepository).openVoteIfValid(eq(1), argThat(endsAt -> endsAt != null));
        var captor = ArgumentCaptor.forClass(com.founder.debateservice.event.vote.VoteOpenedEvent.class);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_OPENED), captor.capture());
        assertThat(captor.getValue().voteEndsAt()).isNotNull();
    }

    @Test
    void openVote_withoutDuration_setsNullVoteEndsAt() {
        var debate = buildLiveDebateVoteClosed(1);
        when(helper.findActiveById(1)).thenReturn(debate);
        when(debateRepository.openVoteIfValid(eq(1), isNull())).thenReturn(1);

        voteService.openVote(1, 1, null);

        verify(debateRepository).openVoteIfValid(eq(1), isNull());
        var captor = ArgumentCaptor.forClass(com.founder.debateservice.event.vote.VoteOpenedEvent.class);
        verify(outboxHelper).saveOutbox(eq("1"), eq("debate"),
                eq(com.founder.debateservice.entity.outbox.EventType.VOTE_OPENED), captor.capture());
        assertThat(captor.getValue().voteEndsAt()).isNull();
    }

}
