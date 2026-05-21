package com.founder.debateapp.service.core;

import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class DebateServiceHelper {

    private static final List<DebateStatus> UPDATABLE_STATUSES = List.of(
            DebateStatus.DRAFT, DebateStatus.SCHEDULED
    );

    private static final List<DebateStatus> JOINABLE_STATUSES = List.of(
            DebateStatus.DRAFT, DebateStatus.SCHEDULED, DebateStatus.LIVE
    );

    private static final List<ParticipantRole> MODERATOR_ROLES = List.of(
            ParticipantRole.CREATOR, ParticipantRole.MODERATOR
    );

    private final DebateRepository debateRepository;
    private final DebateParticipantRepository participantRepository;

    public Debate findActiveById(Integer id) {
        return debateRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(DebateNotFoundException::new);
    }

    public void checkOwnership(Debate debate, Integer userId) {
        if (!debate.getCreatorId().equals(userId)) {
            throw new NotCreatorException();
        }
    }

    public void checkCreatorOrModerator(Debate debate, Integer userId) {
        if (debate.getCreatorId().equals(userId)) return;
        var participant = participantRepository.findByDebateIdAndUserIdAndRoleIn(
                debate.getId(), userId, MODERATOR_ROLES);
        if (participant.isEmpty()) {
            throw new NotCreatorOrModeratorException();
        }
    }

    public void checkUpdatableStatus(Debate debate) {
        if (!UPDATABLE_STATUSES.contains(debate.getStatus())) {
            throw new InvalidDebateStatusException(
                    "Debate can only be updated in DRAFT or SCHEDULED status");
        }
    }

    public void checkJoinableStatus(Debate debate) {
        if (!JOINABLE_STATUSES.contains(debate.getStatus())) {
            throw new InvalidDebateStatusException(
                    "Cannot join a debate with status " + debate.getStatus().name());
        }
    }

    public void checkNotActiveParticipant(Integer debateId, Integer userId) {
        List<ParticipantStatus> activeStatuses = List.of(
                ParticipantStatus.INVITED, ParticipantStatus.ACCEPTED, ParticipantStatus.JOIN_REQUESTED
        );
        if (participantRepository.existsByDebateIdAndUserIdAndStatusIn(debateId, userId, activeStatuses)) {
            throw new AlreadyParticipantException("User is already a participant or has a pending request");
        }
    }

    public void checkCapacity(Debate debate) {
        if (debate.getMaxParticipants() == null) return;
        long current = participantRepository.countAcceptedByDebateIdAndSideNot(
                debate.getId(), ParticipantSide.OBSERVER);
        if (current >= debate.getMaxParticipants()) {
            throw new DebateFullException("Debate has reached maximum capacity of " + debate.getMaxParticipants() + " participants");
        }
    }

    public void checkLiveStatus(Debate debate) {
        if (debate.getStatus() != DebateStatus.LIVE) {
            throw new DebateNotLiveException();
        }
    }

    public void checkVoteOpen(Debate debate) {
        if (debate.getVoteStatus() != VoteStatus.OPEN) {
            throw new VotingNotOpenException();
        }
    }

    public DebateParticipant requireAcceptedObserver(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(NotParticipantException::new);
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new NotParticipantException();
        }
        if (participant.getSide() != ParticipantSide.OBSERVER) {
            throw new OnlyObserverCanVoteException();
        }
        return participant;
    }
}
