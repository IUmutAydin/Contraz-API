package com.founder.debateapp.service.core.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.entity.debate.*;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.exception.error.debate.*;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.event.DebateStartedEvent;
import com.founder.debateapp.event.DebateCompletedEvent;
import com.founder.debateapp.event.DebateDeletedEvent;
import com.founder.debateapp.service.core.DebateServiceHelper;
import com.founder.debateapp.kafka.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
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
    private final DebateServiceHelper helper;

    @Transactional
    public DebateDetailResponse create(Integer creatorId, DebateCreateRequest request) {
        var debate = debateMapper.toEntity(request.settings());
        debate.setCreatorId(creatorId);
        debate.setStatus(request.settings().scheduledAt() != null ? DebateStatus.SCHEDULED : DebateStatus.DRAFT);
        debate.setTags(resolveTags(request.settings().tags()));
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

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_CREATED,
                eventMapper.toDebateCreatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateDetailResponse update(Integer debateId, Integer userId, DebateUpdateRequest request) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, userId);
        helper.checkUpdatableStatus(debate);
        debateMapper.updateFromRequest(request.settings(), debate);
        debate.setTags(resolveTags(request.settings().tags()));
        enforceFormatConstraints(debate);
        debateRepository.save(debate);

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateDetailResponse patch(Integer debateId, Integer userId, DebatePatchRequest request) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, userId);
        helper.checkUpdatableStatus(debate);
        debateMapper.patchFromRequest(request.settings(), debate);
        if (request.settings().tags() != null) {
            debate.setTags(resolveTags(request.settings().tags()));
        }
        enforceFormatConstraints(debate);
        debateRepository.save(debate);

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public void delete(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, userId);
        if (debate.getStatus() == DebateStatus.LIVE) {
            throw new InvalidDebateStatusException("Cannot delete a LIVE debate. Cancel it first.");
        }
        debate.setDeleted(true);
        debateRepository.save(debate);

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_DELETED,
                new DebateDeletedEvent(debate.getId()));
    }

    @Transactional
    public void start(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, userId);
        if (debate.getStatus() != DebateStatus.DRAFT && debate.getStatus() != DebateStatus.SCHEDULED) {
            throw new InvalidDebateStatusException("Debate can only be started from DRAFT or SCHEDULED status");
        }
        debate.setStatus(DebateStatus.LIVE);
        debate.setStartedAt(Instant.now());
        debateRepository.save(debate);

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_STARTED,
                new DebateStartedEvent(
                        debate.getId(),
                        debate.getTitle(),
                        debate.getFormat().name(),
                        debate.getVisibility().name(),
                        debate.getTags().stream().map(Tag::getName).toList(),
                        debate.getCreatorId(),
                        debate.getCreatedAt(),
                        "LIVE",
                        debate.getStartedAt()));
    }

    @Transactional
    public void end(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, userId);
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

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_COMPLETED,
                new DebateCompletedEvent(debate.getId(), "COMPLETED", debate.getEndedAt()));
    }

    @Transactional
    public void cancel(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, userId);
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

        outboxHelper.saveOutbox(debate.getId(), EventType.DEBATE_CANCELLED,
                eventMapper.toDebateCancelledEvent(debate));
    }

    private void enforceFormatConstraints(Debate debate) {
        if (debate.getFormat() == DebateFormat.ONE_VS_ONE) {
            debate.setMaxParticipants(2);
        }
    }

    private Set<Tag> resolveTags(List<String> tagNames) {
        if (tagNames == null || tagNames.isEmpty()) return new HashSet<>();
        var existing = tagRepository.findByNameIgnoreCaseIn(tagNames);
        var existingNames = existing.stream()
                .map(t -> t.getName().toLowerCase())
                .collect(Collectors.toSet());
        var newTags = tagNames.stream()
                .filter(name -> !existingNames.contains(name.toLowerCase()))
                .map(name -> tagRepository.save(Tag.builder().name(name).usageCount(0).build()))
                .toList();
        var result = new HashSet<Tag>(existing);
        result.addAll(newTags);
        return result;
    }
}
