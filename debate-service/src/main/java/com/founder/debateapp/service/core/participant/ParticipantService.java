package com.founder.debateapp.service.core.participant;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.response.debate.ParticipantContextResponse;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.club.InvalidClubScopeException;
import com.founder.debateapp.exception.error.debate.InvalidDebateStatusException;
import com.founder.debateapp.exception.error.participant.AlreadyParticipantException;
import com.founder.debateapp.exception.error.participant.CreatorRoleCannotBeRemovedException;
import com.founder.debateapp.exception.error.participant.KickedParticipantException;
import com.founder.debateapp.exception.error.participant.NotParticipantException;
import com.founder.debateapp.exception.error.participant.ParticipantNotKickedException;
import com.founder.debateapp.mapper.debate.DebateMapper;
import com.founder.debateapp.mapper.event.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.service.access.DebateBlockAccessGuard;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class ParticipantService {

    private final DebateParticipantRepository participantRepository;
    private final EventMapper eventMapper;
    private final DebateMapper debateMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;
    private final UserProfileCacheService userProfileCacheService;
    private final DebateBlockAccessGuard blockAccessGuard;

    @Transactional(readOnly = true)
    public Optional<ParticipantContextResponse> findCurrentParticipant(Integer debateId, Integer userId) {
        helper.findActiveById(debateId);
        return participantRepository.findByDebateIdAndUserId(debateId, userId)
                .map(debateMapper::toParticipantContextResponse);
    }

    @Transactional
    public ParticipantResponse join(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        blockAccessGuard.ensureAllowed(userId, debate.getCreatorId());
        helper.checkJoinableStatus(debate);

        var existing = participantRepository.findByDebateIdAndUserId(debateId, userId);
        if (existing.isPresent()) {
            var participant = existing.get();
            if (participant.getStatus() == ParticipantStatus.KICKED) {
                throw new KickedParticipantException();
            }
            if (isActiveStatus(participant.getStatus())) {
                throw new AlreadyParticipantException("User is already a participant or has a pending request");
            }
            var creator = debate.getCreatorId().equals(userId);
            var status = creator ? ParticipantStatus.ACCEPTED : resolveJoinStatus(debate, userId);
            participant.setStatus(status);
            participant.setSide(ParticipantSide.OBSERVER);
            participant.setRole(creator ? ParticipantRole.CREATOR : ParticipantRole.PARTICIPANT);
            return saveParticipant(participant, status);
        }

        var creator = debate.getCreatorId().equals(userId);
        var status = creator ? ParticipantStatus.ACCEPTED : resolveJoinStatus(debate, userId);
        var participant = DebateParticipant.builder()
                .debate(debate).userId(userId)
                .side(ParticipantSide.OBSERVER)
                .role(creator ? ParticipantRole.CREATOR : ParticipantRole.PARTICIPANT)
                .status(status)
                .build();
        return saveParticipant(participant, status);
    }

    @Transactional
    public ParticipantResponse invite(Integer debateId, Integer inviterId, ParticipantInviteRequest request) {
        var debate = helper.findActiveById(debateId);
        blockAccessGuard.ensureInviteAllowed(inviterId, debate.getCreatorId());
        blockAccessGuard.ensureInviteAllowed(request.userId(), debate.getCreatorId());
        blockAccessGuard.ensureInviteAllowed(request.userId(), inviterId);
        helper.checkCreatorOrModerator(debate, inviterId);

        var participant = participantRepository.findByDebateIdAndUserId(debateId, request.userId())
                .orElseGet(() -> DebateParticipant.builder()
                        .debate(debate)
                        .userId(request.userId())
                        .build());
        if (participant.getStatus() == ParticipantStatus.ACCEPTED) {
            throw new AlreadyParticipantException("User is already an accepted participant");
        }
        if (participant.getStatus() == ParticipantStatus.KICKED) {
            throw new KickedParticipantException();
        }
        participant.setSide(ParticipantSide.OBSERVER);
        participant.setRole(ParticipantRole.PARTICIPANT);
        participant.setStatus(ParticipantStatus.INVITED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debate.getId(), EventType.PARTICIPANT_INVITED,
                eventMapper.toParticipantInvitedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse accept(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("No pending invitation or request found"));
        if (participant.getStatus() != ParticipantStatus.INVITED) {
            throw new InvalidDebateStatusException("Only invited participants can accept");
        }
        var debate = helper.findActiveById(debateId);
        blockAccessGuard.ensureAllowed(userId, debate.getCreatorId());
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_ACCEPTED,
                eventMapper.toParticipantAcceptedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse approve(Integer debateId, Integer userId, Integer approverId) {
        var debate = helper.findActiveById(debateId);
        blockAccessGuard.ensureAllowed(userId, debate.getCreatorId());
        helper.checkCreatorOrModerator(debate, approverId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.JOIN_REQUESTED) {
            throw new InvalidDebateStatusException("Only join-requested participants can be approved");
        }
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_ACCEPTED,
                eventMapper.toParticipantAcceptedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public void decline(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("No pending invitation found"));
        participant.setStatus(ParticipantStatus.DECLINED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_DECLINED,
                eventMapper.toParticipantDeclinedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(userId),
                        findCreatorAndModeratorIds(debateId)));
    }

    @Transactional
    public void leave(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("You are not a participant"));
        if (participant.getStatus() == ParticipantStatus.LEFT || participant.getStatus() == ParticipantStatus.KICKED) {
            return;
        }
        participant.setStatus(ParticipantStatus.LEFT);
        participant.setSide(ParticipantSide.OBSERVER);
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            participant.setRole(ParticipantRole.PARTICIPANT);
        }
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_LEFT,
                eventMapper.toParticipantLeftEvent(participant));
    }

    @Transactional
    public void kick(Integer debateId, Integer userId, Integer moderatorId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, moderatorId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getRole() == ParticipantRole.CREATOR) {
            throw new CreatorRoleCannotBeRemovedException("Cannot kick the creator");
        }
        participant.setStatus(ParticipantStatus.KICKED);
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            participant.setRole(ParticipantRole.PARTICIPANT);
        }
        participant.setSide(ParticipantSide.OBSERVER);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_KICKED,
                eventMapper.toParticipantKickedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
    }

    @Transactional
    public void unkickParticipant(Integer debateId, Integer userId, Integer moderatorId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, moderatorId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.KICKED) {
            throw new ParticipantNotKickedException();
        }
        participant.setStatus(ParticipantStatus.LEFT);
        participant.setSide(ParticipantSide.OBSERVER);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_UNKICKED,
                eventMapper.toParticipantUnkickedEvent(participant));
    }

    @Transactional
    public ParticipantResponse assignModerator(Integer debateId, Integer userId, Integer assignerId) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, assignerId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new InvalidDebateStatusException("Only accepted participants can be assigned as moderator");
        }
        participant.setRole(ParticipantRole.MODERATOR);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_MODERATOR_ASSIGNED,
                eventMapper.toParticipantModeratorAssignedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse removeModerator(Integer debateId, Integer userId, Integer removerId) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, removerId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getRole() != ParticipantRole.MODERATOR) {
            throw new InvalidDebateStatusException("Participant is not a moderator");
        }
        participant.setRole(ParticipantRole.PARTICIPANT);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_MODERATOR_REMOVED,
                eventMapper.toParticipantModeratorRemovedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse changeSide(Integer debateId, Integer userId, Integer changerId, ParticipantSide newSide) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, changerId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new InvalidDebateStatusException("Only accepted participants can have their side changed");
        }
        if (newSide != ParticipantSide.OBSERVER) {
            helper.checkCapacity(debate);
        }
        participant.setSide(newSide);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(debateId, EventType.PARTICIPANT_SIDE_CHANGED,
                eventMapper.toParticipantSideChangedEvent(
                        participant));
        return debateMapper.toParticipantResponse(participant);
    }

    private ParticipantResponse saveParticipant(DebateParticipant participant, ParticipantStatus status) {
        participantRepository.save(participant);
        var eventType = status == ParticipantStatus.ACCEPTED
                ? EventType.PARTICIPANT_JOINED : EventType.PARTICIPANT_JOIN_REQUESTED;
        var profile = userProfileCacheService.getOrLoad(participant.getUserId());
        var event = status == ParticipantStatus.ACCEPTED
                ? eventMapper.toParticipantJoinedEvent(participant, profile)
                : eventMapper.toParticipantJoinRequestedEvent(
                        participant, profile, findCreatorAndModeratorIds(participant.getDebate().getId()));
        outboxHelper.saveOutbox(participant.getDebate().getId(), eventType, event);
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional(readOnly = true)
    public List<Integer> findCreatorAndModeratorIds(Integer debateId) {
        return participantRepository.findUserIdsByDebateIdAndRoleIn(
                debateId, List.of(ParticipantRole.CREATOR, ParticipantRole.MODERATOR));
    }

    private ParticipantStatus resolveJoinStatus(Debate debate, Integer userId) {
        if (debate.getVisibility() == DebateVisibility.CLUB) {
            if (debate.getClub() == null) {
                throw new InvalidClubScopeException("Club debate has no club reference");
            }
            return helper.findAcceptedClub(debate.getClub().getId(), userId).isPresent()
                    ? ParticipantStatus.ACCEPTED : ParticipantStatus.JOIN_REQUESTED;
        }
        return debate.getVisibility() == DebateVisibility.PUBLIC
                ? ParticipantStatus.ACCEPTED : ParticipantStatus.JOIN_REQUESTED;
    }

    private boolean isActiveStatus(ParticipantStatus status) {
        return status == ParticipantStatus.INVITED
                || status == ParticipantStatus.ACCEPTED
                || status == ParticipantStatus.JOIN_REQUESTED;
    }
}
