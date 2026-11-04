package com.founder.debateservice.service.core.debate;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.dto.request.debate.DebatePatchRequest;
import com.founder.debateservice.dto.request.debate.DebateUpdateRequest;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.entity.debate.*;
import com.founder.debateservice.entity.club.ClubMembershipStatus;
import com.founder.debateservice.entity.outbox.EventType;
import com.founder.debateservice.exception.error.club.ClubException;
import com.founder.debateservice.exception.error.debate.DebateException;
import com.founder.debateservice.exception.error.tag.TagException;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.event.EventMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.debate.DebateParticipantRepository;
import com.founder.debateservice.repository.debate.DebateRepository;
import com.founder.debateservice.repository.debate.TagRepository;
import com.founder.debateservice.repository.club.ClubMembershipRepository;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.vote.VoteService;
import com.founder.debateservice.kafka.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.LinkedHashSet;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.*;

@Service
@RequiredArgsConstructor
public class DebateService {

    private static final int ONE_VS_ONE_MAX_DEBATERS = 2;
    private static final int DEFAULT_MAX_DEBATERS = 20;

    private final DebateRepository debateRepository;
    private final DebateParticipantRepository participantRepository;
    private final DebateOutcomeRepository outcomeRepository;
    private final TagRepository tagRepository;
    private final DebateMapper debateMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final DebateServiceHelper helper;
    private final ClubMembershipRepository clubMembershipRepository;
    private final VoteService voteService;

    @Transactional
    public DebateDetailResponse create(Integer creatorId, DebateCreateRequest request) {
        var debate = debateMapper.toEntity(request.settings());
        debate.setCreatorId(creatorId);
        debate.setStatus(request.settings().scheduledAt() != null ? DebateStatus.SCHEDULED : DebateStatus.DRAFT);
        if (request.settings().clubId() != null) {
            debate.setClub(helper.findAcceptedClub(request.settings().clubId(), creatorId)
                    .orElseThrow(() -> new ClubException(CLUB_ACCESS_FORBIDDEN)));
        }
        if (debate.getVisibility() == DebateVisibility.CLUB && debate.getClub() == null) {
            throw new ClubException(CLUB_SCOPE_INVALID);
        }
        debate.setTags(resolveTags(request.settings().tags()));
        applyFormatDebaterLimit(debate, null);
        debateRepository.save(debate);

        var creatorParticipant = DebateParticipant.builder()
                .debate(debate)
                .userId(creatorId)
                .side(ParticipantSide.OBSERVER)
                .role(ParticipantRole.CREATOR)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        participantRepository.save(creatorParticipant);

        incrementTagUsage(debate.getTags());

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_CREATED,
                eventMapper.toDebateCreatedEvent(debate, creatorParticipant.getId()));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateDetailResponse update(Integer debateId, Integer userId, DebateUpdateRequest request) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, userId);
        helper.checkUpdatableStatus(debate);
        Integer currentClubId = debate.getClub() == null ? null : debate.getClub().getId();
        Integer requestedClubId = request.settings().clubId();
        if ((currentClubId == null && requestedClubId != null)
                || (currentClubId != null
                && (requestedClubId == null || currentClubId.intValue() != requestedClubId.intValue()))) {
            throw new ClubException(CLUB_ID_IMMUTABLE);
        }
        DebateFormat previousFormat = debate.getFormat();
        debateMapper.updateFromRequest(request.settings(), debate);
        if (debate.getVisibility() == DebateVisibility.CLUB && debate.getClub() == null) {
            throw new ClubException(CLUB_SCOPE_INVALID);
        }
        applyFormatDebaterLimit(debate, previousFormat);
        debate.setTags(resolveTags(request.settings().tags()));
        debateRepository.save(debate);

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public DebateDetailResponse patch(Integer debateId, Integer userId, DebatePatchRequest request) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, userId);
        helper.checkUpdatableStatus(debate);
        if (request.settings().clubId() != null) {
            Integer currentClubId = debate.getClub() == null ? null : debate.getClub().getId();
            if (currentClubId == null || currentClubId.intValue() != request.settings().clubId().intValue()) {
                throw new ClubException(CLUB_ID_IMMUTABLE);
            }
        }
        DebateFormat previousFormat = debate.getFormat();
        debateMapper.patchFromRequest(request.settings(), debate);
        if (debate.getVisibility() == DebateVisibility.CLUB && debate.getClub() == null) {
            throw new ClubException(CLUB_SCOPE_INVALID);
        }
        applyFormatDebaterLimit(debate, previousFormat);
        if (request.settings().tags() != null) {
            debate.setTags(resolveTags(request.settings().tags()));
        }
        debateRepository.save(debate);

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));

        return debateMapper.toResponse(debate);
    }

    @Transactional
    public void delete(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkOwnership(debate, userId);
        if (debate.getStatus() == DebateStatus.LIVE) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }
        decrementTagUsage(debate.getTags());
        debate.setDeleted(true);
        debateRepository.save(debate);

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_DELETED,
                DebateDeletedEvent.builder().debateId(debate.getId()).build());
    }

    @Transactional
    public void deleteByAdmin(Integer debateId) {
        var debate = debateRepository.findById(debateId)
                .orElseThrow(() -> new DebateException(DEBATE_NOT_FOUND));
        if (debate.isDeleted()) {
            return;
        }

        decrementTagUsage(debate.getTags());
        debate.setDeleted(true);
        debateRepository.save(debate);

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_DELETED,
                DebateDeletedEvent.builder().debateId(debate.getId()).build());
    }

    @Transactional
    public void restore(Integer debateId) {
        var debate = debateRepository.findById(debateId)
                .orElseThrow(() -> new DebateException(DEBATE_NOT_FOUND));
        if (!debate.isDeleted()) {
            return;
        }

        incrementTagUsage(debate.getTags());
        debate.setDeleted(false);
        debateRepository.save(debate);

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_UPDATED,
                eventMapper.toDebateUpdatedEvent(debate));
    }

    @Transactional
    public void start(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, userId);
        Instant now = Instant.now();
        int updated = debateRepository.startIfValid(debateId, now);
        if (updated == 0) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_STARTED,
                eventMapper.toDebateStartedEvent(
                        debate, now, recipientUserIds(debate)));
    }

    @Transactional
    public void end(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, userId);
        if (debate.getVoteStatus() == VoteStatus.OPEN) {
            voteService.closeVote(debateId, userId);
        }
        Instant now = Instant.now();
        int updated = debateRepository.endIfValid(debateId, now);
        if (updated == 0) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }

        if (outcomeRepository.findByDebateId(debateId).isEmpty()) {
            DebateOutcome outcome = DebateOutcome.builder()
                    .debate(debate)
                    .resultType(ResultType.NO_CONTEST)
                    .totalVotesCast(0)
                    .forVotes(0)
                    .againstVotes(0)
                    .decidedAt(Instant.now())
                    .build();
            outcomeRepository.save(outcome);
        }

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_COMPLETED,
                eventMapper.toDebateCompletedEvent(
                        debate, now, recipientUserIds(debate)));
    }

    @Transactional
    public void cancel(Integer debateId, Integer userId) {
        var debate = helper.findActiveById(debateId);
        helper.checkCreatorOrModerator(debate, userId);
        if (debate.getStatus() != DebateStatus.SCHEDULED) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }

        int updated = debateRepository.cancelIfValid(debateId, DebateStatus.SCHEDULED, Instant.now());
        if (updated == 0) {
            throw new DebateException(DEBATE_STATE_INVALID);
        }

        outboxHelper.saveOutbox(String.valueOf(debate.getId()), "debate", EventType.DEBATE_CANCELLED,
                eventMapper.toDebateCancelledEvent(
                        debate, recipientUserIds(debate)));
    }

    @Transactional
    public void deplete(Integer debateId) {
        Instant now = Instant.now();
        int updated = debateRepository.depleteIfValid(debateId, now);
        if (updated == 0) return;

        var debate = debateRepository.findByIdAndDeletedFalse(debateId).orElse(null);
        if (debate != null && outcomeRepository.findByDebateId(debateId).isEmpty()) {
            outcomeRepository.save(DebateOutcome.builder()
                    .debate(debate)
                    .resultType(ResultType.NO_CONTEST)
                    .totalVotesCast(0)
                    .forVotes(0)
                    .againstVotes(0)
                    .decidedAt(now)
                    .build());
        }

        if (debate == null) {
            throw new IllegalStateException("Debate not found after depletion");
        }
        outboxHelper.saveOutbox(String.valueOf(debateId), "debate", EventType.DEBATE_DEPLETED,
                eventMapper.toDebateDepletedEvent(
                        debate, now, recipientUserIds(debate)));
    }

    private void applyFormatDebaterLimit(Debate debate, DebateFormat previousFormat) {
        DebateFormat requestedFormat = debate.getFormat();
        if (requestedFormat == DebateFormat.ONE_VS_ONE) {
            if (previousFormat == null) {
                debate.setMaxDebaters(ONE_VS_ONE_MAX_DEBATERS);
                return;
            }
            if (requestedFormat != previousFormat) {
                if (participantRepository.countAcceptedByDebateIdAndSideNot(
                        debate.getId(), ParticipantSide.OBSERVER) > ONE_VS_ONE_MAX_DEBATERS) {
                    throw new DebateException(DEBATE_DEBATER_CAPACITY_REACHED);
                }
                debate.setMaxDebaters(ONE_VS_ONE_MAX_DEBATERS);
            }
            return;
        }
        if (previousFormat == DebateFormat.ONE_VS_ONE) {
            debate.setMaxDebaters(DEFAULT_MAX_DEBATERS);
        }
    }

    private Set<Tag> resolveTags(List<String> tagNames) {
        if (tagNames == null || tagNames.isEmpty()) return new HashSet<>();
        List<Tag> resolved = tagRepository.findByNameIgnoreCaseIn(tagNames);
        if (resolved.size() != tagNames.size()) {
            Set<String> missing = new HashSet<>(tagNames.stream().map(String::toLowerCase).toList());
            resolved.forEach(t -> missing.remove(t.getName().toLowerCase()));
            throw new TagException(TAG_NOT_FOUND);
        }
        return new HashSet<>(resolved);
    }

    private void incrementTagUsage(Set<Tag> tags) {
        if (tags == null || tags.isEmpty()) return;
        tags.forEach(tag -> tag.setUsageCount(tag.getUsageCount() + 1));
        tagRepository.saveAll(tags);
    }

    private void decrementTagUsage(Set<Tag> tags) {
        if (tags == null || tags.isEmpty()) return;
        tags.forEach(tag -> tag.setUsageCount(Math.max(0, tag.getUsageCount() - 1)));
        tagRepository.saveAll(tags);
    }

    private List<Integer> recipientUserIds(Debate debate) {
        var recipientUserIds = new LinkedHashSet<>(participantRepository.findAcceptedUserIdsByDebateId(debate.getId()));
        if (debate.getClub() != null) {
            recipientUserIds.addAll(clubMembershipRepository.findUserIdsByClubIdAndStatus(
                    debate.getClub().getId(), ClubMembershipStatus.ACCEPTED));
        }
        return List.copyOf(recipientUserIds);
    }
}
