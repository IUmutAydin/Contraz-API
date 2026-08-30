package com.founder.debateapp.service.core.vote;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.event.vote.VoteClosedEvent;
import com.founder.debateapp.event.vote.VoteOpenedEvent;
import com.founder.debateapp.exception.error.debate.InvalidDebateStatusException;
import com.founder.debateapp.mapper.event.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class VoteService {

    private final VoteRepository voteRepository;
    private final DebateRepository debateRepository;
    private final DebateOutcomeRepository outcomeRepository;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;

    @Transactional
    public void castVote(Integer debateId, Integer voterId, VoteRequest request) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        helper.checkVoteOpen(debate);
        helper.requireAcceptedObserver(debateId, voterId);

        var existingVote = voteRepository.findByDebateIdAndVoterId(debateId, voterId);
        if (existingVote.isPresent()) {
            var vote = existingVote.get();
            String previousSide = vote.getSide().name();
            vote.setSide(request.side());
            voteRepository.save(vote);

            outboxHelper.saveOutbox(debateId, EventType.VOTE_CAST,
                    eventMapper.toVoteCastEvent(vote, previousSide));
        } else {
            var vote = Vote.builder()
                    .debate(debate)
                    .voterId(voterId)
                    .side(request.side())
                    .build();
            voteRepository.save(vote);

            outboxHelper.saveOutbox(debateId, EventType.VOTE_CAST,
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
            throw new InvalidDebateStatusException("Voting is already open or debate is not live");
        }

        outboxHelper.saveOutbox(debateId, EventType.VOTE_OPENED,
                new VoteOpenedEvent(debateId, "OPEN", voteEndsAt));
    }

    @Transactional
    public void closeVote(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        helper.checkCreatorOrModerator(debate, userId);
        int updated = debateRepository.closeVoteIfValid(debateId);
        if (updated == 0) {
            throw new InvalidDebateStatusException("Voting is already closed");
        }

        long forVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.FOR);
        long againstVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.AGAINST);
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

        DebateOutcome outcome = DebateOutcome.builder()
                .debate(debate)
                .winningSide(winningSide)
                .resultType(resultType)
                .totalVotesCast((int) totalVotes)
                .forVotes((int) forVotes)
                .againstVotes((int) againstVotes)
                .decidedAt(Instant.now())
                .build();
        outcomeRepository.save(outcome);

        outboxHelper.saveOutbox(debateId, EventType.VOTE_CLOSED,
                new VoteClosedEvent(debateId, "COMPLETED"));
    }

    public VoteCountResponse getVoteCounts(Integer debateId) {
        var forVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.FOR);
        var againstVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.AGAINST);
        var debate = debateRepository.findByIdAndDeletedFalse(debateId).orElse(null);
        String voteStatus = debate != null ? debate.getVoteStatus().name() : null;
        Instant voteEndsAt = debate != null ? debate.getVoteEndsAt() : null;
        return VoteCountResponse.builder()
                .forVotes(forVotes)
                .againstVotes(againstVotes)
                .totalVotes(forVotes + againstVotes)
                .voteStatus(voteStatus)
                .voteEndsAt(voteEndsAt)
                .build();
    }
}
