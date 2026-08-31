package com.founder.debateapp.service.core;

import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.club.Club;
import com.founder.debateapp.entity.club.ClubMembershipStatus;
import com.founder.debateapp.exception.error.debate.DebateFullException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.InvalidDebateStatusException;
import com.founder.debateapp.exception.error.debate.NotCreatorException;
import com.founder.debateapp.exception.error.debate.NotCreatorOrModeratorException;
import com.founder.debateapp.exception.error.participant.NotParticipantException;
import com.founder.debateapp.exception.error.vote.OnlyObserverCanVoteException;
import com.founder.debateapp.exception.error.vote.VotingNotOpenException;
import com.founder.debateapp.repository.club.ClubMembershipRepository;
import com.founder.debateapp.repository.club.ClubRepository;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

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
    private final ClubRepository clubRepository;
    private final ClubMembershipRepository clubMembershipRepository;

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

    public Optional<Club> findAcceptedClub(Integer clubId, Integer userId) {
        if (!clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                clubId, userId, ClubMembershipStatus.ACCEPTED)) {
            return Optional.empty();
        }
        return Optional.of(clubRepository.getReferenceById(clubId));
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

    public DebateParticipant requireAcceptedParticipant(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(NotParticipantException::new);
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new NotParticipantException();
        }
        return participant;
    }
}
