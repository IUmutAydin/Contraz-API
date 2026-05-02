package com.founder.debateapp.service.core.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.service.sync.event.DebateStartedEvent;
import com.founder.debateapp.service.sync.event.DebateCompletedEvent;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DebateService {

    private final DebateRepository debateRepository;
    private final DebateParticipantRepository participantRepository;
    private final TagRepository tagRepository;
    private final DebateMapper debateMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;

    private static final java.util.List<ParticipantRole> MODERATOR_ROLES = Arrays.asList(
            ParticipantRole.CREATOR, ParticipantRole.MODERATOR
    );

    @Transactional
    public DebateResponse create(User creator, DebateCreateRequest request) {
        var debate = debateMapper.toEntity(request);
        debate.setCreator(creator);
        debate.setSlug(generateSlug(request.title()));
        debate.setStatus(request.scheduledAt() != null ? DebateStatus.SCHEDULED : DebateStatus.DRAFT);
        debate.setTags(resolveTags(request.tags()));
        debateRepository.save(debate);

        var creatorParticipant = DebateParticipant.builder()
                .debate(debate)
                .user(creator)
                .role(ParticipantRole.CREATOR)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        participantRepository.save(creatorParticipant);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_CREATED,
                eventMapper.toDebateCreatedEvent(debate));

        outboxHelper.publishAndSave(AggregateType.PARTICIPANT, creatorParticipant.getId(),
                EventType.PARTICIPANT_JOINED,
                eventMapper.toParticipantJoinedEvent(creatorParticipant));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateResponse update(Integer debateId, User currentUser, DebateUpdateRequest request) {
        var debate = findActiveById(debateId);
        checkOwnership(debate, currentUser.getId());
        debateMapper.updateFromRequest(request, debate);
        debate.setTags(resolveTags(request.tags()));
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateResponse patch(Integer debateId, User currentUser, DebatePatchRequest request) {
        var debate = findActiveById(debateId);
        checkOwnership(debate, currentUser.getId());
        debateMapper.patchFromRequest(request, debate);
        if (request.tags() != null) {
            debate.setTags(resolveTags(request.tags()));
        }
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public void delete(Integer debateId, User currentUser) {
        var debate = findActiveById(debateId);
        checkOwnership(debate, currentUser.getId());
        debate.setDeleted(true);
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));
    }

    @Transactional
    public void start(Integer debateId, User currentUser) {
        var debate = findActiveById(debateId);
        checkCreatorOrModerator(debate, currentUser.getId());
        if (debate.getStatus() != DebateStatus.DRAFT && debate.getStatus() != DebateStatus.SCHEDULED) {
            throw new InvalidDebateStatusException("Debate can only be started from DRAFT or SCHEDULED status");
        }
        debate.setStatus(DebateStatus.LIVE);
        debate.setStartedAt(Instant.now());
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_STARTED,
                new DebateStartedEvent(debate.getId(), "LIVE", debate.getStartedAt()));
    }

    @Transactional
    public void end(Integer debateId, User currentUser) {
        var debate = findActiveById(debateId);
        checkCreatorOrModerator(debate, currentUser.getId());
        if (debate.getStatus() != DebateStatus.LIVE) {
            throw new InvalidDebateStatusException("Debate can only be ended from LIVE status");
        }
        debate.setStatus(DebateStatus.COMPLETED);
        debate.setEndedAt(Instant.now());
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_COMPLETED,
                new DebateCompletedEvent(debate.getId(), "COMPLETED", debate.getEndedAt()));
    }

    @Transactional
    public void cancel(Integer debateId, User currentUser) {
        var debate = findActiveById(debateId);
        checkCreatorOrModerator(debate, currentUser.getId());
        if (debate.getStatus() == DebateStatus.COMPLETED || debate.getStatus() == DebateStatus.CANCELLED) {
            throw new InvalidDebateStatusException("Debate cannot be cancelled from COMPLETED or CANCELLED status");
        }
        debate.setStatus(DebateStatus.CANCELLED);
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_CANCELLED,
                eventMapper.toDebateCancelledEvent(debate));
    }

    public Debate findActiveById(Integer id) {
        return debateRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(DebateNotFoundException::new);
    }

    private void checkOwnership(Debate debate, Integer userId) {
        if (!debate.getCreator().getId().equals(userId)) {
            throw new NotCreatorException();
        }
    }

    private void checkCreatorOrModerator(Debate debate, Integer userId) {
        if (debate.getCreator().getId().equals(userId)) return;
        var participant = participantRepository.findByDebateIdAndUserIdAndRoleIn(
                debate.getId(), userId, MODERATOR_ROLES);
        if (participant.isEmpty()) {
            throw new NotCreatorOrModeratorException();
        }
    }

    private String generateSlug(String title) {
        var base = title.toLowerCase()
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-");
        return base + "-" + System.currentTimeMillis();
    }

    private Set<Tag> resolveTags(java.util.List<String> tagNames) {
        if (tagNames == null || tagNames.isEmpty()) return new HashSet<>();
        return tagNames.stream().map(name -> {
            var slug = name.toLowerCase().replaceAll("[^a-z0-9]", "-");
            return tagRepository.findByNameIgnoreCase(name)
                    .orElseGet(() -> {
                        var tag = Tag.builder().name(name).slug(slug).usageCount(0).build();
                        return tagRepository.save(tag);
                    });
        }).collect(Collectors.toSet());
    }
}
