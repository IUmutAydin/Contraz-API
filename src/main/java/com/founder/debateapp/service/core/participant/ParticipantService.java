package com.founder.debateapp.service.core.participant;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.OperationNotPermittedException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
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
    private final OutboxHelper outboxHelper;

    private static final List<DebateStatus> JOINABLE_STATUSES = List.of(DebateStatus.DRAFT, DebateStatus.SCHEDULED, DebateStatus.LIVE);

    @Transactional
    public ParticipantResponse join(Integer debateId, User user, ParticipantJoinRequest request) {
        var debate = findActiveDebate(debateId);
        if (debate.getVisibility() != DebateVisibility.PUBLIC) {
            throw new OperationNotPermittedException("This debate requires an invitation to join");
        }
        if (!JOINABLE_STATUSES.contains(debate.getStatus())) {
            throw new OperationNotPermittedException("Cannot join a debate with status " + debate.getStatus().name());
        }
        checkNotAlreadyParticipant(debateId, user.getId());

        var participant = DebateParticipant.builder()
                .debate(debate)
                .user(user)
                .side(request != null ? request.side() : null)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        participantRepository.save(participant);

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, participant.getId(),
                EventType.PARTICIPANT_JOINED, eventMapper.toParticipantJoinedEvent(participant));

        return toResponse(participant);
    }

    @Transactional
    public ParticipantResponse invite(Integer debateId, User inviter, ParticipantInviteRequest request) {
        var debate = findActiveDebate(debateId);
        checkCreator(debate, inviter.getId());

        var targetUser = com.founder.debateapp.entity.user.User.builder().id(request.userId()).build();
        checkNotAlreadyParticipant(debateId, request.userId());

        var participant = DebateParticipant.builder()
                .debate(debate)
                .user(targetUser)
                .side(request.side())
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.INVITED)
                .build();
        participantRepository.save(participant);

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, participant.getId(),
                EventType.PARTICIPANT_INVITED, eventMapper.toParticipantInvitedEvent(participant));

        return toResponse(participant);
    }

    @Transactional
    public ParticipantResponse accept(Integer debateId, User user) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, user.getId())
                .orElseThrow(() -> new OperationNotPermittedException("No pending invitation found"));
        if (participant.getStatus() != ParticipantStatus.INVITED) {
            throw new OperationNotPermittedException("Only invited participants can accept");
        }
        participant.setStatus(ParticipantStatus.ACCEPTED);
        participantRepository.save(participant);

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, participant.getId(),
                EventType.PARTICIPANT_ACCEPTED, eventMapper.toParticipantAcceptedEvent(participant));

        return toResponse(participant);
    }

    @Transactional
    public void decline(Integer debateId, User user) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, user.getId())
                .orElseThrow(() -> new OperationNotPermittedException("No pending invitation found"));
        participant.setStatus(ParticipantStatus.DECLINED);
        participantRepository.save(participant);
    }

    @Transactional
    public void leave(Integer debateId, User user) {
        var participant = participantRepository.findByDebateIdAndUserId(debateId, user.getId())
                .orElseThrow(() -> new OperationNotPermittedException("You are not a participant"));
        if (participant.getRole() == ParticipantRole.CREATOR) {
            throw new OperationNotPermittedException("Creator cannot leave the debate");
        }
        participant.setStatus(ParticipantStatus.LEFT);
        participantRepository.save(participant);

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, participant.getId(),
                EventType.PARTICIPANT_LEFT, eventMapper.toParticipantLeftEvent(participant));
    }

    @Transactional
    public void kick(Integer debateId, Integer userId, User creator) {
        var debate = findActiveDebate(debateId);
        checkCreator(debate, creator.getId());
        var participant = participantRepository.findByDebateIdAndUserId(debateId, userId)
                .orElseThrow(() -> new OperationNotPermittedException("Participant not found"));
        participant.setStatus(ParticipantStatus.KICKED);
        participantRepository.save(participant);

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, participant.getId(),
                EventType.PARTICIPANT_LEFT, eventMapper.toParticipantLeftEvent(participant));
    }

    private Debate findActiveDebate(Integer id) {
        return debateRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(DebateNotFoundException::new);
    }

    private void checkCreator(Debate debate, Integer userId) {
        if (!debate.getCreator().getId().equals(userId)) {
            throw new OperationNotPermittedException("Only the creator can perform this action");
        }
    }

    private void checkNotAlreadyParticipant(Integer debateId, Integer userId) {
        var activeStatuses = Arrays.asList(ParticipantStatus.INVITED, ParticipantStatus.ACCEPTED);
        if (participantRepository.existsByDebateIdAndUserIdAndStatusIn(debateId, userId, activeStatuses)) {
            throw new OperationNotPermittedException("User is already a participant");
        }
    }

    private ParticipantResponse toResponse(DebateParticipant p) {
        return new ParticipantResponse(
                p.getId(),
                p.getUser().getId(),
                p.getUser().getFirstName(),
                p.getUser().getLastName(),
                p.getUser().getUserNameField(),
                p.getSide() != null ? p.getSide().name() : null,
                p.getRole().name(),
                p.getStatus().name(),
                p.getCreatedAt()
        );
    }
}
