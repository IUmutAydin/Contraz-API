package com.founder.debateapp.service.query;

import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.DebateOutcome;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateQueryService {

    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;
    private final VoteService voteService;
    private final DebateCacheService debateCacheService;
    private final DebateOutcomeRepository outcomeRepository;
    private final DocumentMapper documentMapper;

    public Page<DebateListResponse> list(String status, String visibility, String format,
                                          List<String> tags, String search, Pageable pageable) {
        var page = sessionService.search(status, visibility, format, tags, search, true, pageable);
        return page.map(doc -> {
            int count = resolveParticipantCount(doc.getDebateId(), doc.getStatus());
            return documentMapper.toListResponse(doc, count);
        });
    }

    public DebateDetailResponse detail(Integer debateId, Integer userId) {
        var doc = sessionService.findByDebateIdWithReadAccess(debateId, userId);
        int count = resolveParticipantCount(doc.getDebateId(), doc.getStatus());
        DebateDetailResponse response = documentMapper.toDetailResponse(doc, count);

        DebateDetailResponse.Outcome outcome = outcomeRepository.findByDebateId(debateId)
                .map(this::toOutcome)
                .orElse(null);

        return response.withOutcome(outcome);
    }

    public VoteCountResponse votes(Integer debateId, Integer userId) {
        var session = sessionService.findByDebateIdWithReadAccess(debateId, userId);
        if ("LIVE".equals(session.getStatus())) {
            var cached = debateCacheService.getCachedVoteCounts(debateId);
            if (cached != null) {
                log.debug("Vote cache hit for debateId={}", debateId);
                return cached;
            }
        }
        return voteService.getVoteCounts(debateId);
    }

    public List<DebateListResponse> liveDebates() {
        var cachedDebates = debateCacheService.getAllCachedLiveDebates();
        return cachedDebates.stream()
                .map(this::toListResponse)
                .toList();
    }

    private DebateDetailResponse.Outcome toOutcome(DebateOutcome entity) {
        return DebateDetailResponse.Outcome.builder()
                .winningSide(entity.getWinningSide() != null ? entity.getWinningSide().name() : null)
                .resultType(entity.getResultType().name())
                .totalVotesCast(entity.getTotalVotesCast())
                .forVotes(entity.getForVotes())
                .againstVotes(entity.getAgainstVotes())
                .decidedAt(entity.getDecidedAt())
                .build();
    }

    private DebateListResponse toListResponse(CachedLiveDebate c) {
        int debateId = Integer.parseInt(c.id());
        Integer participantCount = debateCacheService.isParticipantsCached(debateId)
                ? (int) debateCacheService.getCachedParticipantCount(debateId)
                : null;

        return DebateListResponse.builder()
                .debateId(debateId)
                .title(c.title())
                .topic(c.topic())
                .status(c.status())
                .format(c.format())
                .visibility(c.visibility())
                .tags(c.tags() != null && !c.tags().isBlank()
                        ? Arrays.asList(c.tags().split(",")) : Collections.emptyList())
                .creatorFirstName(c.creatorFirstName())
                .creatorLastName(c.creatorLastName())
                .creatorUserName(c.creatorUserName())
                .scheduledAt(c.scheduledAt() != null ? Instant.parse(c.scheduledAt()) : null)
                .startedAt(c.startedAt() != null ? Instant.parse(c.startedAt()) : null)
                .durationMinutes(c.durationMinutes())
                .createdAt(c.createdAt() != null ? Instant.parse(c.createdAt()) : null)
                .participantCount(participantCount)
                .build();
    }

    private int resolveParticipantCount(Integer debateId, String status) {
        if ("LIVE".equals(status) && debateCacheService.isParticipantsCached(debateId)) {
            int count = debateCacheService.getCachedParticipantCount(debateId);
            if (count > 0) return count;
        }
        return (int) participantDocumentService.countAcceptedParticipants(debateId);
    }
}
