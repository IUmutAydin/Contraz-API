package com.founder.debateservice.service.core.vote;

import com.founder.debateservice.dto.request.debate.MvpVoteRequest;
import com.founder.debateservice.entity.debate.Debate;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.MvpVote;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.MvpVoteRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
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
    private final DebateRepository debateRepository;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;

    @Transactional
    public void castVote(Integer debateId, Integer voterId, MvpVoteRequest request) {
        Debate debate = debateRepository.findByIdAndDeletedFalseForVoteCast(debateId)
                .orElseThrow(() -> new DebateException(BusinessErrorCodes.DEBATE_NOT_FOUND));
        helper.checkLiveStatus(debate);
        helper.checkVoteOpen(debate);

        helper.requireAcceptedParticipant(debateId, voterId);
        Integer candidateId = request.candidateId();
        if (candidateId.equals(voterId)) {
            throw new VoteException(BusinessErrorCodes.SELF_VOTE_FORBIDDEN);
        }

        DebateParticipant candidate = participantRepository.findByDebateIdAndUserId(debateId, candidateId)
                .orElseThrow(() -> new VoteException(BusinessErrorCodes.MVP_CANDIDATE_INELIGIBLE));
        if (candidate.getStatus() != ParticipantStatus.ACCEPTED
                || candidate.getSide() == null
                || candidate.getSide() == ParticipantSide.OBSERVER) {
            throw new VoteException(BusinessErrorCodes.MVP_CANDIDATE_INELIGIBLE);
        }

        var existingVote = mvpVoteRepository.findByDebateIdAndVoterIdForUpdate(debateId, voterId);
        if (existingVote.isPresent()) {
            var vote = existingVote.get();
            if (vote.getCandidateId().equals(candidateId)) {
                return;
            }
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
