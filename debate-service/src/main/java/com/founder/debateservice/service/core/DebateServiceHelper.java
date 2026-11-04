package com.founder.debateservice.service.core;

import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.entity.club.Club;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.exception.error.vote.VoteException;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.repository.club.ClubRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;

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
                .orElseThrow(() -> new DebateException(DEBATE_NOT_FOUND));
    }

    public Debate findActiveByIdForUpdate(Integer id) {
        return debateRepository.findByIdAndDeletedFalseForUpdate(id)
                .orElseThrow(() -> new DebateException(DEBATE_NOT_FOUND));
    }

    public boolean isLive(Integer debateId) {
        return debateRepository.findByIdAndDeletedFalse(debateId)
                .map(debate -> debate.getStatus() == DebateStatus.LIVE)
                .orElse(false);
    }

    public void checkOwnership(Debate debate, Integer userId) {
        if (!debate.getCreatorId().equals(userId)) {
            throw new DebateException(CREATOR_PERMISSION_REQUIRED);
        }
    }

    public void checkCreatorOrModerator(Debate debate, Integer userId) {
        if (debate.getCreatorId().equals(userId)) return;
        var participant = participantRepository.findByDebateIdAndUserIdAndRoleIn(
                debate.getId(), userId, MODERATOR_ROLES);
        if (participant.isEmpty()) {
            throw new DebateException(MANAGEMENT_PERMISSION_REQUIRED);
        }
    }

    public void checkUpdatableStatus(Debate debate) {
        if (!UPDATABLE_STATUSES.contains(debate.getStatus())) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }
    }

    public void checkJoinableStatus(Debate debate) {
        if (!JOINABLE_STATUSES.contains(debate.getStatus())) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }
    }

    public Optional<Club> findAcceptedClub(Integer clubId, Integer userId) {
        if (!clubMembershipRepository.existsByClubIdAndUserIdAndStatus(
                clubId, userId, ClubMembershipStatus.ACCEPTED)) {
            return Optional.empty();
        }
        return Optional.of(clubRepository.getReferenceById(clubId));
    }

    public void checkRoomCapacity(Debate debate) {
        long current = participantRepository.countByDebateIdAndStatus(
                debate.getId(), ParticipantStatus.ACCEPTED);
        if (current >= debate.getMaxParticipants()) {
            throw new DebateException(DEBATE_CAPACITY_REACHED);
        }
    }

    public void checkDebaterCapacity(Debate debate) {
        long current = participantRepository.countAcceptedByDebateIdAndSideNot(
                debate.getId(), ParticipantSide.OBSERVER);
        if (current >= debate.getMaxDebaters()) {
            throw new DebateException(DEBATE_DEBATER_CAPACITY_REACHED);
        }
    }

    public void checkLiveStatus(Debate debate) {
        if (debate.getStatus() != DebateStatus.LIVE) {
            throw new DebateException(DEBATE_NOT_LIVE);
        }
    }

    public void checkVoteOpen(Debate debate) {
        if (debate.getVoteStatus() != VoteStatus.OPEN) {
            throw new VoteException(VOTING_NOT_OPEN);
        }
    }

    public DebateParticipant requireAcceptedObserver(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new ParticipantException(PARTICIPATION_REQUIRED));
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new ParticipantException(PARTICIPATION_REQUIRED);
        }
        if (participant.getSide() != ParticipantSide.OBSERVER) {
            throw new VoteException(OBSERVER_SIDE_REQUIRED);
        }
        return participant;
    }

    public DebateParticipant requireAcceptedParticipant(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new ParticipantException(PARTICIPATION_REQUIRED));
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new ParticipantException(PARTICIPATION_REQUIRED);
        }
        return participant;
    }
}
