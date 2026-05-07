package com.founder.debateapp.service.core.participant;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ParticipantService {

    private final DebateParticipantRepository participantRepository;
    private final DebateRepository debateRepository;
    private final EventMapper eventMapper;
    private final DebateMapper debateMapper;
    private final OutboxHelper outboxHelper;

    private static final List<DebateStatus> JOINABLE_STATUSES = List.of(
            DebateStatus.DRAFT, DebateStatus.SCHEDULED, DebateStatus.LIVE
    );

    private static final List<ParticipantStatus> ACTIVE_STATUSES = Arrays.asList(
            ParticipantStatus.INVITED, ParticipantStatus.ACCEPTED, ParticipantStatus.JOIN_REQUESTED
    );

    private static final List<ParticipantStatus> COUNTED_STATUSES = List.of(
            ParticipantStatus.ACCEPTED
    );

    private static final List<ParticipantRole> MODERATOR_ROLES = Arrays.asList(
            ParticipantRole.CREATOR, ParticipantRole.MODERATOR
    );

    @Transactional
    public ParticipantResponse join(Integer debateId, Integer userId, ParticipantJoinRequest request) {
        var debate = findActiveDebate(debateId);
        checkJoinableStatus(debate);
        checkCapacity(debate);

        var existing = participantRepository.findByDebateIdAndUserId(debateId, userId);
        if (existing.isPresent()) {
            var participant = existing.get();
            if (ACTIVE_STATUSES.contains(participant.getStatus())) {
                throw new AlreadyParticipantException("User is already a participant or has a pending request");
            }
            var status = resolveJoinStatus(debate, participant.getStatus());
            participant.setStatus(status);
            if (request != null) participant.setSide(request.side());
            return saveAndPublish(participant, status);
        }

        var status = debate.getVisibility() == DebateVisibility.PUBLIC
                ? ParticipantStatus.ACCEPTED : ParticipantStatus.JOIN_REQUESTED;
        var participant = DebateParticipant.builder()
                .debate(debate).userId(userId)
                .side(request != null ? request.side() : null)
                .role(ParticipantRole.PARTICIPANT)
                .status(status)
                .build();
        return saveAndPublish(participant, status);
    }

    private ParticipantStatus resolveJoinStatus(Debate debate, ParticipantStatus currentStatus) {
        if (currentStatus == ParticipantStatus.KICKED) {
            return ParticipantStatus.JOIN_REQUESTED;
        }
        return debate.getVisibility() == DebateVisibility.PUBLIC
                ? ParticipantStatus.ACCEPTED : ParticipantStatus.JOIN_REQUESTED;
    }

    private ParticipantResponse saveAndPublish(DebateParticipant participant, ParticipantStatus status) {
        participantRepository.save(participant);
        var eventType = status == ParticipantStatus.ACCEPTED
                ? EventType.PARTICIPANT_JOINED : EventType.PARTICIPANT_JOIN_REQUESTED;
        var event = status == ParticipantStatus.ACCEPTED
                ? eventMapper.toParticipantJoinedEvent(participant)
                : eventMapper.toParticipantJoinRequestedEvent(participant);
        publishEvent(participant, eventType, event);
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse invite(Integer debateId, Integer inviterId, ParticipantInviteRequest request) {
        var debate = findActiveDebate(debateId);
        checkCreatorOrModerator(debate, inviterId);
        checkCapacity(debate);

        checkNotActiveParticipant(debateId, request.userId());

        var participant = DebateParticipant.builder()
                .debate(debate).userId(request.userId())
                .side(request.side())
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.INVITED)
                .build();
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_INVITED,
                eventMapper.toParticipantInvitedEvent(participant));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse accept(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("No pending invitation or request found"));
        if (participant.getStatus() != ParticipantStatus.INVITED) {
            throw new InvalidDebateStatusException("Only invited participants can accept");
        }
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_ACCEPTED,
                eventMapper.toParticipantAcceptedEvent(participant));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse approve(Integer debateId, Integer userId, Integer approverId) {
        var debate = findActiveDebate(debateId);
        checkCreatorOrModerator(debate, approverId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.JOIN_REQUESTED) {
            throw new InvalidDebateStatusException("Only join-requested participants can be approved");
        }
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_ACCEPTED,
                eventMapper.toParticipantAcceptedEvent(participant));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public void decline(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("No pending invitation found"));
        participant.setStatus(ParticipantStatus.DECLINED);
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_DECLINED,
                eventMapper.toParticipantDeclinedEvent(participant));
    }

    @Transactional
    public void leave(Integer debateId, Integer userId) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("You are not a participant"));
        if (participant.getRole() == ParticipantRole.CREATOR) {
            throw new CreatorRoleCannotBeRemovedException("Creator cannot leave the debate");
        }
        participant.setStatus(ParticipantStatus.LEFT);
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            participant.setRole(ParticipantRole.PARTICIPANT);
        }
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_LEFT,
                eventMapper.toParticipantLeftEvent(participant));
    }

    @Transactional
    public void kick(Integer debateId, Integer userId, Integer moderatorId) {
        var debate = findActiveDebate(debateId);
        checkCreatorOrModerator(debate, moderatorId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getRole() == ParticipantRole.CREATOR) {
            throw new CreatorRoleCannotBeRemovedException("Cannot kick the creator");
        }
        participant.setStatus(ParticipantStatus.KICKED);
        if (participant.getRole() == ParticipantRole.MODERATOR) {
            participant.setRole(ParticipantRole.PARTICIPANT);
        }
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_KICKED,
                eventMapper.toParticipantKickedEvent(participant));
    }

    @Transactional
    public ParticipantResponse assignModerator(Integer debateId, Integer userId, Integer assignerId) {
        var debate = findActiveDebate(debateId);
        checkCreator(debate, assignerId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new InvalidDebateStatusException("Only accepted participants can be assigned as moderator");
        }
        participant.setRole(ParticipantRole.MODERATOR);
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_MODERATOR_ASSIGNED,
                eventMapper.toParticipantModeratorAssignedEvent(participant));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse removeModerator(Integer debateId, Integer userId, Integer removerId) {
        var debate = findActiveDebate(debateId);
        checkCreator(debate, removerId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getRole() != ParticipantRole.MODERATOR) {
            throw new InvalidDebateStatusException("Participant is not a moderator");
        }
        participant.setRole(ParticipantRole.PARTICIPANT);
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_MODERATOR_REMOVED,
                eventMapper.toParticipantModeratorRemovedEvent(participant));
        return debateMapper.toParticipantResponse(participant);
    }

    @Transactional
    public ParticipantResponse changeSide(Integer debateId, Integer userId, Integer changerId, ParticipantSide newSide) {
        var debate = findActiveDebate(debateId);
        checkCreatorOrModerator(debate, changerId);
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new NotParticipantException("Participant not found"));
        if (participant.getStatus() != ParticipantStatus.ACCEPTED) {
            throw new InvalidDebateStatusException("Only accepted participants can have their side changed");
        }
        participant.setSide(newSide);
        participantRepository.save(participant);
        publishEvent(participant, EventType.PARTICIPANT_SIDE_CHANGED,
                eventMapper.toParticipantSideChangedEvent(participant));
        return debateMapper.toParticipantResponse(participant);
    }

    private Debate findActiveDebate(Integer id) {
        return debateRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(DebateNotFoundException::new);
    }

    private void checkJoinableStatus(Debate debate) {
        if (!JOINABLE_STATUSES.contains(debate.getStatus())) {
            throw new InvalidDebateStatusException(
                    "Cannot join a debate with status " + debate.getStatus().name());
        }
    }

    private void checkCreator(Debate debate, Integer userId) {
        if (!debate.getCreatorId().equals(userId)) {
            throw new NotCreatorException();
        }
    }

    private void checkCreatorOrModerator(Debate debate, Integer userId) {
        if (debate.getCreatorId().equals(userId)) return;
        var participant = participantRepository
                .findByDebateIdAndUserIdAndRoleIn(debate.getId(), userId, MODERATOR_ROLES);
        if (participant.isEmpty()) {
            throw new NotCreatorOrModeratorException();
        }
    }

    private void checkNotActiveParticipant(Integer debateId, Integer userId) {
        if (participantRepository.existsByDebateIdAndUserIdAndStatusIn(debateId, userId, ACTIVE_STATUSES)) {
            throw new AlreadyParticipantException("User is already a participant or has a pending request");
        }
    }

    private void checkCapacity(Debate debate) {
        if (debate.getMaxParticipants() == null) return;
        long current = participantRepository.countByDebateIdAndStatusIn(debate.getId(), COUNTED_STATUSES);
        if (current >= debate.getMaxParticipants()) {
            throw new DebateFullException("Debate has reached maximum capacity of " + debate.getMaxParticipants() + " participants");
        }
    }

    private void publishEvent(DebateParticipant participant, EventType eventType, Object event) {
        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, participant.getId(), eventType, event);
    }
}
