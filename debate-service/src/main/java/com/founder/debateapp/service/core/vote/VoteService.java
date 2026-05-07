package com.founder.debateapp.service.core.vote;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.entity.debate.Vote;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class VoteService {

    private final VoteRepository voteRepository;
    private final DebateRepository debateRepository;
    private final DebateParticipantRepository participantRepository;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;

    @Transactional
    public void castVote(Integer debateId, Integer voterId, VoteRequest request) {
        var debate = debateRepository.findByIdAndDeletedFalse(debateId)
                .orElseThrow(DebateNotFoundException::new);
        if (debate.getStatus() != DebateStatus.LIVE) {
            throw new DebateNotLiveException();
        }

        var participant = participantRepository.findByDebateIdAndUserId(debateId, voterId)
                .orElseThrow(NotParticipantException::new);
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new NotParticipantException();
        }
        if (participant.getSide() != ParticipantSide.OBSERVER) {
            throw new OnlyObserverCanVoteException();
        }

        var existingVote = voteRepository.findByDebateIdAndVoterId(debateId, voterId);
        if (existingVote.isPresent()) {
            var vote = existingVote.get();
            String previousSide = vote.getSide().name();
            vote.setSide(request.side());
            voteRepository.save(vote);

            outboxHelper.publishAndSave(AggregateType.VOTE, vote.getId(), EventType.VOTE_CAST,
                    eventMapper.toVoteCastEvent(vote, previousSide));
        } else {
            var vote = Vote.builder()
                    .debate(debate)
                    .voterId(voterId)
                    .side(request.side())
                    .build();
            voteRepository.save(vote);

            outboxHelper.publishAndSave(AggregateType.VOTE, vote.getId(), EventType.VOTE_CAST,
                    eventMapper.toVoteCastEvent(vote));
        }
    }

    public VoteCountResponse getVoteCounts(Integer debateId) {
        var forVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.FOR);
        var againstVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.AGAINST);
        return new VoteCountResponse(forVotes, againstVotes, forVotes + againstVotes);
    }
}
