package com.founder.debateapp.service.core.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.event.sync.DebateStartedEvent;
import com.founder.debateapp.event.sync.DebateCompletedEvent;
import com.founder.debateapp.event.sync.DebateDeletedEvent;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DebateService {

    private final DebateRepository debateRepository;
    private final DebateParticipantRepository participantRepository;
    private final DebateOutcomeRepository outcomeRepository;
    private final VoteRepository voteRepository;
    private final TagRepository tagRepository;
    private final DebateMapper debateMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;

    private static final List<ParticipantRole> MODERATOR_ROLES = Arrays.asList(
            ParticipantRole.CREATOR, ParticipantRole.MODERATOR
    );

    private static final List<DebateStatus> UPDATABLE_STATUSES = List.of(
            DebateStatus.DRAFT, DebateStatus.SCHEDULED
    );

    @Transactional
    public DebateResponse create(Integer creatorId, DebateCreateRequest request) {
        var debate = debateMapper.toEntity(request);
        debate.setCreatorId(creatorId);
        debate.setSlug(generateSlug(request.title()));
        debate.setStatus(request.scheduledAt() != null ? DebateStatus.SCHEDULED : DebateStatus.DRAFT);
        debate.setTags(resolveTags(request.tags()));
        enforceFormatConstraints(debate);
        debateRepository.save(debate);

        var creatorParticipant = DebateParticipant.builder()
                .debate(debate)
                .userId(creatorId)
                .side(ParticipantSide.OBSERVER)
                .role(ParticipantRole.CREATOR)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        participantRepository.save(creatorParticipant);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_CREATED,
                eventMapper.toDebateCreatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateResponse update(Integer debateId, Integer userId, DebateUpdateRequest request) {
        var debate = findActiveById(debateId);
        checkOwnership(debate, userId);
        checkUpdatableStatus(debate);
        debateMapper.updateFromRequest(request, debate);
        debate.setTags(resolveTags(request.tags()));
        enforceFormatConstraints(debate);
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateResponse patch(Integer debateId, Integer userId, DebatePatchRequest request) {
        var debate = findActiveById(debateId);
        checkOwnership(debate, userId);
        checkUpdatableStatus(debate);
        debateMapper.patchFromRequest(request, debate);
        if (request.tags() != null) {
            debate.setTags(resolveTags(request.tags()));
        }
        enforceFormatConstraints(debate);
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public void delete(Integer debateId, Integer userId) {
        var debate = findActiveById(debateId);
        checkOwnership(debate, userId);
        if (debate.getStatus() == DebateStatus.LIVE) {
            throw new InvalidDebateStatusException("Cannot delete a LIVE debate. Cancel it first.");
        }
        debate.setDeleted(true);
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_DELETED,
                new DebateDeletedEvent(debate.getId()));
    }

    @Transactional
    public void start(Integer debateId, Integer userId) {
        var debate = findActiveById(debateId);
        checkCreatorOrModerator(debate, userId);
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
    public void end(Integer debateId, Integer userId) {
        var debate = findActiveById(debateId);
        checkCreatorOrModerator(debate, userId);
        if (debate.getStatus() != DebateStatus.LIVE) {
            throw new InvalidDebateStatusException("Debate can only be ended from LIVE status");
        }

        long forVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.FOR);
        long againstVotes = voteRepository.countByDebateIdAndSide(debateId, ParticipantSide.AGAINST);
        long totalVotes = forVotes + againstVotes;

        ParticipantSide winningSide = null;
        ResultType resultType;

        if (totalVotes == 0) {
            resultType = ResultType.NO_CONTEST;
        } else if (forVotes > againstVotes) {
            winningSide = ParticipantSide.FOR;
            resultType = ResultType.WINNER;
        } else if (againstVotes > forVotes) {
            winningSide = ParticipantSide.AGAINST;
            resultType = ResultType.WINNER;
        } else {
            resultType = ResultType.DRAW;
        }

        DebateOutcome outcome = DebateOutcome.builder()
                .debate(debate)
                .winningSide(winningSide)
                .resultType(resultType)
                .totalVotesCast((int) totalVotes)
                .forVotes((int) forVotes)
                .againstVotes((int) againstVotes)
                .decidedAt(Instant.now())
                .build();
        outcomeRepository.save(outcome);

        debate.setStatus(DebateStatus.COMPLETED);
        debate.setEndedAt(Instant.now());
        debateRepository.save(debate);

        outboxHelper.publishAndSave(AggregateType.DEBATE, debate.getId(), EventType.DEBATE_COMPLETED,
                new DebateCompletedEvent(debate.getId(), "COMPLETED", debate.getEndedAt()));
    }

    @Transactional
    public void cancel(Integer debateId, Integer userId) {
        var debate = findActiveById(debateId);
        checkCreatorOrModerator(debate, userId);
        if (debate.getStatus() == DebateStatus.COMPLETED || debate.getStatus() == DebateStatus.CANCELLED) {
            throw new InvalidDebateStatusException("Debate cannot be cancelled from COMPLETED or CANCELLED status");
        }

        DebateOutcome outcome = DebateOutcome.builder()
                .debate(debate)
                .resultType(ResultType.CANCELLED)
                .totalVotesCast(0)
                .forVotes(0)
                .againstVotes(0)
                .decidedAt(Instant.now())
                .build();
        outcomeRepository.save(outcome);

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
        if (!debate.getCreatorId().equals(userId)) {
            throw new NotCreatorException();
        }
    }

    private void checkCreatorOrModerator(Debate debate, Integer userId) {
        if (debate.getCreatorId().equals(userId)) return;
        var participant = participantRepository.findByDebateIdAndUserIdAndRoleIn(
                debate.getId(), userId, MODERATOR_ROLES);
        if (participant.isEmpty()) {
            throw new NotCreatorOrModeratorException();
        }
    }

    private void checkUpdatableStatus(Debate debate) {
        if (!UPDATABLE_STATUSES.contains(debate.getStatus())) {
            throw new InvalidDebateStatusException(
                    "Debate can only be updated in DRAFT or SCHEDULED status");
        }
    }

    private void enforceFormatConstraints(Debate debate) {
        if (debate.getFormat() == DebateFormat.ONE_VS_ONE) {
            debate.setMaxParticipants(2);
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
