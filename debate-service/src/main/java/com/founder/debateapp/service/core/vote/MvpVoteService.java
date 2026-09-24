package com.founder.debateapp.service.core.vote;

import com.founder.debateapp.dto.request.debate.MvpVoteRequest;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.MvpVote;
import com.founder.debateapp.entity.debate.MvpVoteResult;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.vote.VoteException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import com.founder.debateapp.mapper.event.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.MvpVoteRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MvpVoteService {

    private final MvpVoteRepository mvpVoteRepository;
    private final DebateParticipantRepository participantRepository;
    private final DebateOutcomeRepository outcomeRepository;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;

    @Transactional
    public void castVote(Integer debateId, Integer voterId, MvpVoteRequest request) {
        Debate debate = helper.findActiveById(debateId);
        helper.checkLiveStatus(debate);
        helper.checkVoteOpen(debate);

        helper.requireAcceptedParticipant(debateId, voterId);
        Integer candidateId = request.candidateId();
        if (candidateId.equals(voterId)) {
            throw new VoteException(BusinessErrorCodes.SELF_VOTE_FORBIDDEN);
        }

        DebateParticipant candidate = participantRepository.findByDebateIdAndUserId(debateId, candidateId)
                .orElseThrow(() -> new VoteException(BusinessErrorCodes.MVP_CANDIDATE_INELIGIBLE));
        if (candidate.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new VoteException(BusinessErrorCodes.MVP_CANDIDATE_INELIGIBLE);
        }

        var existingVote = mvpVoteRepository.findByDebateIdAndVoterId(debateId, voterId);
        if (existingVote.isPresent()) {
            var vote = existingVote.get();
            Integer previousCandidateId = vote.getCandidateId();
            vote.setCandidateId(candidateId);
            mvpVoteRepository.save(vote);
            outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.MVP_VOTE_CAST,
                    eventMapper.toMvpVoteCastEvent(vote, previousCandidateId));
            return;
        }

        var vote = MvpVote.builder()
                .debate(debate)
                .voterId(voterId)
                .candidateId(candidateId)
                .build();
        mvpVoteRepository.save(vote);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.MVP_VOTE_CAST,
                eventMapper.toMvpVoteCastEvent(vote, null));
    }

    @Transactional(readOnly = true)
    public List<MvpVoteResult> getResults(Integer debateId) {
        var outcome = outcomeRepository.findByDebateId(debateId).orElse(null);
        if (outcome == null || outcome.getMvpVotes() == null) {
            return List.of();
        }
        return outcome.getMvpVotes();
    }
}
