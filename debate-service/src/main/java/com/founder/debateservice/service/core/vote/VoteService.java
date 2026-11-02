package com.founder.debateservice.service.core.vote;

import com.founder.debateservice.dto.request.debate.VoteRequest;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.event.vote.VoteClosedEvent;
import com.founder.debateservice.event.vote.VoteOpenedEvent;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.mapper.vote.MvpVoteMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.MvpVoteRepository.CandidateVoteCount;
import com.founder.debateservice.repository.debate.MvpVoteRepository;
import com.founder.debateservice.repository.debate.VoteRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import static java.util.Comparator.comparingLong;

@Service
@RequiredArgsConstructor
public class VoteService {

    private final VoteRepository voteRepository;
    private final DebateRepository debateRepository;
    private final DebateOutcomeRepository outcomeRepository;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;
    private final DebateMvpVoteCacheService mvpVoteCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final MvpVoteRepository mvpVoteRepository;
    private final UserProfileCacheService userProfileCacheService;
    private final MvpVoteMapper mvpVoteMapper;

    @Transactional
    public void castVote(Integer debateId, Integer voterId, VoteRequest request) {
        var debate = debateRepository.findByIdAndDeletedFalseForVoteCast(debateId)
                .orElseThrow(() -> new DebateException(BusinessErrorCodes.DEBATE_NOT_FOUND));
        helper.checkLiveStatus(debate);
        helper.checkVoteOpen(debate);
        helper.requireAcceptedObserver(debateId, voterId);

        var existingVote = voteRepository.findByDebateIdAndVoterIdForUpdate(debateId, voterId);
        if (existingVote.isPresent()) {
            var vote = existingVote.get();
            if (vote.getSide() == request.side()) {
                return;
            }
            String previousSide = vote.getSide().name();
            vote.setSide(request.side());
            voteRepository.save(vote);

            outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.VOTE_CAST,
                    eventMapper.toVoteCastEvent(vote, previousSide));
        } else {
            var vote = Vote.builder()
                    .debate(debate)
                    .voterId(voterId)
                    .side(request.side())
                    .build();
            voteRepository.save(vote);

            outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.VOTE_CAST,
                    eventMapper.toVoteCastEvent(vote));
        }
    }

    @Transactional
    public void openVote(Integer debateId, Integer userId, Integer durationSeconds) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        helper.checkCreatorOrModerator(debate, userId);
        Instant voteEndsAt = durationSeconds != null ? Instant.now().plusSeconds(durationSeconds) : null;
        int updated = debateRepository.openVoteIfValid(debateId, voteEndsAt);
        if (updated == 0) {
            throw new VoteException(BusinessErrorCodes.VOTING_STATE_INVALID);
        }

        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.VOTE_OPENED,
                new VoteOpenedEvent(debateId, "OPEN", voteEndsAt));
    }

    @Transactional
    public void closeVote(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        helper.checkCreatorOrModerator(debate, userId);
        int updated = debateRepository.closeVoteIfValid(debateId);
        if (updated == 0) {
            throw new VoteException(BusinessErrorCodes.VOTING_STATE_INVALID);
        }

        var voteCounts = voteCacheService.getCachedVoteCounts(debateId);
        if (voteCounts == null) {
            voteCounts = loadVoteCountsFromDatabase(debateId);
        }
        DebateOutcome outcome = buildTeamOutcome(debate, voteCounts);
        if (mvpVoteRepository.existsByDebateId(debateId)) {
            var mvpVotes = mvpVoteCacheService.getCachedMvpVotes(debateId);
            if (mvpVotes == null) {
                mvpVotes = loadMvpVotesFromDatabase(debateId);
            }
            outcome.setMvpVotes(mvpVotes);
        }
        outcomeRepository.save(outcome);

        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.VOTE_CLOSED,
                new VoteClosedEvent(debateId, "COMPLETED"));
    }

    private DebateOutcome buildTeamOutcome(Debate debate, VoteCountResponse voteCounts) {
        long forVotes = voteCounts == null ? 0 : voteCounts.forVotes();
        long againstVotes = voteCounts == null ? 0 : voteCounts.againstVotes();
        long totalVotes = forVotes + againstVotes;

        ParticipantSide winningSide = null;
        ResultType resultType;
        if (totalVotes == 0) {
            resultType = ResultType.NO_CONTEST;
        } else if (forVotes > againstVotes) {
            winningSide = ParticipantSide.FOR;
            resultType = ResultType.WINNER;
        } else if (againstVotes > forVotes) {
            winningSide = ParticipantSide.AGAINST;
            resultType = ResultType.WINNER;
        } else {
            resultType = ResultType.DRAW;
        }

        return DebateOutcome.builder()
                .debate(debate)
                .winningSide(winningSide)
                .resultType(resultType)
                .totalVotesCast((int) totalVotes)
                .forVotes((int) forVotes)
                .againstVotes((int) againstVotes)
                .decidedAt(Instant.now())
                .build();
    }

    private VoteCountResponse loadVoteCountsFromDatabase(Integer debateId) {
        long forVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.FOR);
        long againstVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.AGAINST);
        return VoteCountResponse.builder()
                .forVotes(forVotes)
                .againstVotes(againstVotes)
                .totalVotes(forVotes + againstVotes)
                .build();
    }

    private List<MvpVoteResult> loadMvpVotesFromDatabase(Integer debateId) {
        var voteCounts = new ArrayList<Map.Entry<Integer, Long>>();
        for (CandidateVoteCount count : mvpVoteRepository.countByDebateIdGroupByCandidate(debateId)) {
            voteCounts.add(Map.entry(count.getCandidateId(), count.getVoteCount()));
        }
        if (voteCounts.isEmpty()) {
            return List.of();
        }
        voteCounts.sort(comparingLong(Map.Entry<Integer, Long>::getValue)
                .reversed()
                .thenComparingInt(Map.Entry::getKey));

        var candidateIds = new LinkedHashSet<Integer>();
        for (var voteCount : voteCounts) {
            candidateIds.add(voteCount.getKey());
        }
        var profiles = userProfileCacheService.getOrLoadBatch(candidateIds);
        var results = new ArrayList<MvpVoteResult>(voteCounts.size());
        for (var voteCount : voteCounts) {
            results.add(mvpVoteMapper.toResult(
                    voteCount.getKey(), voteCount.getValue(), profiles.get(voteCount.getKey())));
        }
        return results;
    }

}
