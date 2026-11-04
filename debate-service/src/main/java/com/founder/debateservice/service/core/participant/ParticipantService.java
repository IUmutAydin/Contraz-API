package com.founder.debateservice.service.core.participant;

import com.founder.debateservice.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateservice.dto.response.debate.ParticipantContextResponse;
import com.founder.debateservice.dto.response.debate.InviteCandidateResponse;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.exception.error.club.ClubException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.participant.ParticipantException;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.access.DebateBlockAccessGuard;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;

@Service
@RequiredArgsConstructor
public class ParticipantService {

    private final DebateParticipantRepository participantRepository;
    private final DebateRepository debateRepository;
    private final EventMapper eventMapper;
    private final DebateMapper debateMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;
    private final UserProfileCacheService userProfileCacheService;
    private final DebateBlockAccessGuard blockAccessGuard;
    private final MongoUserProfileRepository userProfileRepository;
    private final DocumentMapper documentMapper;

    @Transactional(readOnly = true)
    public Optional<ParticipantContextResponse> findCurrentParticipant(Integer debateId, Integer userId) {
        helper.findActiveById(debateId);
        return participantRepository.findByDebateIdAndUserId(debateId, userId)
                .map(debateMapper::toParticipantContextResponse);
    }

    @Transactional(readOnly = true)
    public Page<InviteCandidateResponse> searchInviteCandidates(Integer debateId, Integer requesterId,
                                                                String query, Pageable pageable) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, requesterId);
        blockAccessGuard.ensureInviteAllowed(requesterId, debate.getCreatorId());

        var excludedUserIds = new HashSet<>(participantRepository.findUserIdsByDebateIdAndStatusNot(
                debateId, ParticipantStatus.LEFT));
        excludedUserIds.addAll(blockAccessGuard.findBlockedUserIdsForInvite(requesterId, debate.getCreatorId()));

        return userProfileRepository.searchActiveUsers(query, excludedUserIds, pageable)
                .map(documentMapper::toInviteCandidateResponse);
    }

    @Transactional
    public ParticipantResponse join(Integer debateId, Integer userId) {
        var debate = helper.findActiveByIdForUpdate(debateId);
        blockAccessGuard.ensureAllowed(userId, debate.getCreatorId());

        var existing = participantRepository.findByDebateIdAndUserIdForUpdate(debateId, userId);
        if (existing.isPresent()) {
            var participant = existing.get();
            if (participant.getStatus() == ParticipantStatus.KICKED) {
                throw new ParticipantException(PARTICIPANT_KICKED);
            }
            if (participant.getStatus() == ParticipantStatus.JOIN_REQUESTED) {
                return debateMapper.toParticipantResponse(participant);
            }
            if (participant.getStatus() == ParticipantStatus.ACCEPTED) {
                return debateMapper.toParticipantResponse(participant);
            }
        }
        helper.checkJoinableStatus(debate);

        if (existing.isPresent()) {
            var participant = existing.get();
            if (participant.getStatus() == ParticipantStatus.INVITED) {
                throw new ParticipantException(PARTICIPANT_CONFLICT);
            }
            var creator = debate.getCreatorId().equals(userId);
            var status = creator ? ParticipantStatus.ACCEPTED : resolveJoinStatus(debate, userId);
            ensureRoomCapacityForJoiner(debate, creator, status);
            participant.setStatus(status);
            participant.setSide(ParticipantSide.OBSERVER);
            participant.setRole(creator ? ParticipantRole.CREATOR : ParticipantRole.PARTICIPANT);
            return saveParticipant(participant, status);
        }

        var creator = debate.getCreatorId().equals(userId);
        var status = creator ? ParticipantStatus.ACCEPTED : resolveJoinStatus(debate, userId);
        ensureRoomCapacityForJoiner(debate, creator, status);
        var participant = DebateParticipant.builder()
                .debate(debate).userId(userId)
                .side(ParticipantSide.OBSERVER)
                .role(creator ? ParticipantRole.CREATOR : ParticipantRole.PARTICIPANT)
                .status(status)
                .build();
        return saveParticipant(participant, status);
    }

    private void ensureRoomCapacityForJoiner(Debate debate, boolean creator, ParticipantStatus status) {
        if (creator || status != ParticipantStatus.ACCEPTED) {
            return;
        }
        helper.checkRoomCapacity(debate);
    }

    @Transactional
    public ParticipantResponse invite(Integer debateId, Integer inviterId, ParticipantInviteRequest request) {
        var debate = helper.findActiveById(debateId);
        blockAccessGuard.ensureInviteAllowed(inviterId, debate.getCreatorId());
        blockAccessGuard.ensureInviteAllowed(request.userId(), debate.getCreatorId());
        blockAccessGuard.ensureInviteAllowed(request.userId(), inviterId);
        helper.checkCreatorOrModerator(debate, inviterId);

        var existing = participantRepository.findByDebateIdAndUserIdForUpdate(debateId, request.userId());
        if (existing.isPresent()) {
            var current = existing.get();
            if (current.getStatus() == ParticipantStatus.ACCEPTED) {
                throw new ParticipantException(PARTICIPANT_CONFLICT);
            }
            if (current.getStatus() == ParticipantStatus.KICKED) {
                throw new ParticipantException(PARTICIPANT_KICKED);
            }
            if (current.getStatus() == ParticipantStatus.INVITED) {
                return debateMapper.toParticipantResponse(current);
            }
        }
        var participant = existing.orElseGet(() -> DebateParticipant.builder()
                .debate(debate)
                .userId(request.userId())
                .build());
        participant.setSide(ParticipantSide.OBSERVER);
        participant.setRole(ParticipantRole.PARTICIPANT);
        participant.setStatus(ParticipantStatus.INVITED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.PARTICIPANT_INVITED,
                eventMapper.toParticipantInvitedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse accept(Integer debateId, Integer userId) {
        var debate = helper.findActiveByIdForUpdate(debateId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() == ParticipantStatus.ACCEPTED) {
            return debateMapper.toParticipantResponse(participant);
        }
        if (participant.getStatus() != ParticipantStatus.INVITED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        blockAccessGuard.ensureAllowed(userId, debate.getCreatorId());
        helper.checkRoomCapacity(debate);
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_ACCEPTED,
                eventMapper.toParticipantAcceptedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse approve(Integer debateId, Integer userId, Integer approverId) {
        var debate = helper.findActiveByIdForUpdate(debateId);
        blockAccessGuard.ensureAllowed(userId, debate.getCreatorId());
        helper.checkCreatorOrModerator(debate, approverId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() == ParticipantStatus.ACCEPTED) {
            return debateMapper.toParticipantResponse(participant);
        }
        if (participant.getStatus() != ParticipantStatus.JOIN_REQUESTED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        helper.checkRoomCapacity(debate);
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_ACCEPTED,
                eventMapper.toParticipantAcceptedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public void decline(Integer debateId, Integer userId) {
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() == ParticipantStatus.DECLINED) {
            return;
        }
        if (participant.getStatus() != ParticipantStatus.INVITED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        participant.setStatus(ParticipantStatus.DECLINED);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_DECLINED,
                eventMapper.toParticipantDeclinedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(userId),
                        findCreatorAndModeratorIds(debateId)));
    }

    @Transactional
    public void leave(Integer debateId, Integer userId) {
        var debate = debateRepository.findByIdAndDeletedFalseForUpdate(debateId).orElse(null);
        if (debate == null || (debate.getStatus() != DebateStatus.LIVE
                && debate.getStatus() != DebateStatus.SCHEDULED)) {
            return;
        }

        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() == ParticipantStatus.LEFT || participant.getStatus() == ParticipantStatus.KICKED) {
            return;
        }
        participant.setStatus(ParticipantStatus.LEFT);
        participant.setSide(ParticipantSide.OBSERVER);
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            participant.setRole(ParticipantRole.PARTICIPANT);
        }
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_LEFT,
                eventMapper.toParticipantLeftEvent(
                        participant, userProfileCacheService.getOrLoad(participant.getUserId())));
    }

    @Transactional
    public void kick(Integer debateId, Integer userId, Integer moderatorId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, moderatorId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getRole() == ParticipantRole.CREATOR) {
            throw new ParticipantException(CREATOR_ROLE_PROTECTED);
        }
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        participant.setStatus(ParticipantStatus.KICKED);
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            participant.setRole(ParticipantRole.PARTICIPANT);
        }
        participant.setSide(ParticipantSide.OBSERVER);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_KICKED,
                eventMapper.toParticipantKickedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
    }

    @Transactional
    public void unkickParticipant(Integer debateId, Integer userId, Integer moderatorId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, moderatorId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() != ParticipantStatus.KICKED) {
            throw new ParticipantException(PARTICIPANT_NOT_KICKED);
        }
        participant.setStatus(ParticipantStatus.LEFT);
        participant.setSide(ParticipantSide.OBSERVER);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_UNKICKED,
                eventMapper.toParticipantUnkickedEvent(
                        participant, userProfileCacheService.getOrLoad(participant.getUserId())));
    }

    @Transactional
    public ParticipantResponse assignModerator(Integer debateId, Integer userId, Integer assignerId) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, assignerId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            return debateMapper.toParticipantResponse(participant);
        }
        participant.setRole(ParticipantRole.MODERATOR);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_MODERATOR_ASSIGNED,
                eventMapper.toParticipantModeratorAssignedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse removeModerator(Integer debateId, Integer userId, Integer removerId) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, removerId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        if (participant.getRole() == ParticipantRole.PARTICIPANT) {
            return debateMapper.toParticipantResponse(participant);
        }
        if (participant.getRole() != ParticipantRole.MODERATOR) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }
        participant.setRole(ParticipantRole.PARTICIPANT);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_MODERATOR_REMOVED,
                eventMapper.toParticipantModeratorRemovedEvent(
                        participant,
                        userProfileCacheService.getOrLoad(participant.getUserId())));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse changeSide(Integer debateId, Integer userId, Integer changerId, ParticipantSide newSide) {
        var debate = debateRepository.findByIdAndDeletedFalseForUpdate(debateId)
                .orElseThrow(() -> new DebateException(DEBATE_NOT_FOUND));
        helper.checkCreatorOrModerator(debate, changerId);
        var participant = lockedParticipant(debateId, userId);
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new ParticipantException(PARTICIPANT_STATE_INVALID);
        }

        if (participant.getSide() == newSide) {
            return debateMapper.toParticipantResponse(participant);
        }

        var previousSide = participant.getSide();
        var wasCountingTowardCapacity = previousSide == ParticipantSide.FOR
                || previousSide == ParticipantSide.AGAINST;
        var willCountTowardCapacity = newSide == ParticipantSide.FOR
                || newSide == ParticipantSide.AGAINST;
        if (willCountTowardCapacity && !wasCountingTowardCapacity) {
            helper.checkDebaterCapacity(debate);
        }
        participant.setSide(newSide);
        participantRepository.save(participant);
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.PARTICIPANT_SIDE_CHANGED,
                eventMapper.toParticipantSideChangedEvent(
                        participant, userProfileCacheService.getOrLoad(participant.getUserId()), previousSide));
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
        outboxHelper.saveOutbox(String.valueOf(participant.getDebate().getId()), "debate", eventType, event);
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
                throw new ClubException(CLUB_SCOPE_INVALID);
            }
            return helper.findAcceptedClub(debate.getClub().getId(), userId).isPresent()
                    ? ParticipantStatus.ACCEPTED : ParticipantStatus.JOIN_REQUESTED;
        }
        return debate.getVisibility() == DebateVisibility.PUBLIC
                ? ParticipantStatus.ACCEPTED : ParticipantStatus.JOIN_REQUESTED;
    }

    private DebateParticipant lockedParticipant(Integer debateId, Integer userId) {
        return participantRepository.findByDebateIdAndUserIdForUpdate(debateId, userId)
                .orElseThrow(() -> new ParticipantException(PARTICIPATION_REQUIRED));
    }

}
