package com.founder.debateapp.service.query;

import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.ParticipantDocumentService;
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateQueryService {

    private final SessionService sessionService;
    private final DebateDocumentHelper helper;
    private final ArgumentService argumentService;
    private final ParticipantDocumentService participantDocumentService;
    private final ReactionService reactionService;
    private final ReactionCacheService reactionCacheService;
    private final VoteService voteService;
    private final DebateCacheService debateCacheService;
    private final DebateOutcomeRepository outcomeRepository;
    private final DocumentMapper documentMapper;
    private final DebateMapper debateMapper;
    private final CacheMapper cacheMapper;

    public Page<DebateListResponse> list(String status, String visibility, String format,
                                          List<String> tags, String search, Pageable pageable) {
        var page = sessionService.search(status, visibility, format, tags, search, true, pageable);
        return page.map(doc -> {
            int count = resolveParticipantCount(doc.getDebateId(), doc.getStatus());
            return documentMapper.toListResponse(doc, count);
        });
    }

    public DebateDetailResponse detail(Integer debateId, Integer userId) {
        var doc = helper.findByDebateIdWithReadAccess(debateId, userId);
        int count = resolveParticipantCount(doc.getDebateId(), doc.getStatus());
        DebateDetailResponse response = documentMapper.toDetailResponse(doc, count);

        var outcome = outcomeRepository.findByDebateId(debateId)
                .map(debateMapper::toOutcome)
                .orElse(null);

        return response.withOutcome(outcome);
    }

    public VoteCountResponse votes(Integer debateId, Integer userId) {
        var session = helper.findByDebateIdWithReadAccess(debateId, userId);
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
                .map(c -> {
                    int debateId = Integer.parseInt(c.id());
                    Integer participantCount = debateCacheService.isParticipantsCached(debateId)
                            ? (int) debateCacheService.getCachedParticipantCount(debateId)
                            : null;
                    return cacheMapper.toListResponse(c).withParticipantCount(participantCount);
                })
                .toList();
    }

    public Page<ParticipantResponse> participants(Integer debateId, Integer userId, String status, Pageable pageable) {
        helper.requireReadAccess(debateId, userId);
        if (debateCacheService.isParticipantsCached(debateId)) {
            return debateCacheService.getLiveParticipants(debateId, status, pageable);
        }
        return participantDocumentService.getParticipantsPaginated(debateId, status, pageable);
    }

    public ArgumentPageResponse arguments(Integer debateId, Integer userId, String cursor, String direction, int limit) {
        helper.requireAcceptedForRead(debateId, userId);
        int capped = Math.min(Math.max(limit, 1), 100);
        int fetchLimit = capped + 1;

        List<DebateArgumentDocument> arguments;
        boolean hasOlder = false;
        boolean hasNewer = false;

        if (cursor == null) {
            arguments = argumentService.findRecentArguments(debateId, fetchLimit);
            hasOlder = arguments.size() > capped;
            if (hasOlder) arguments = arguments.subList(0, capped);
        } else {
            var cursorArg = argumentService.findByArgumentIdOrThrow(debateId, cursor);
            var cursorCreatedAt = cursorArg.getCreatedAt();

            if ("AFTER".equalsIgnoreCase(direction)) {
                arguments = argumentService.findArgumentsAfter(debateId, cursorCreatedAt, fetchLimit);
                hasNewer = arguments.size() > capped;
                if (hasNewer) arguments = arguments.subList(0, capped);
            } else {
                arguments = argumentService.findArgumentsBefore(debateId, cursorCreatedAt, fetchLimit);
                hasOlder = arguments.size() > capped;
                if (hasOlder) arguments = arguments.subList(0, capped);
            }
        }

        var argIds = arguments.stream().map(DebateArgumentDocument::getArgumentId).toList();
        Map<String, Map<String, Integer>> counts = debateCacheService.isDebateCached(debateId)
                ? reactionCacheService.getGroupedCounts(debateId, argIds)
                : reactionService.findReactionCountsByArgumentIds(debateId, argIds);

        return documentMapper.toArgumentPageResponse(
                arguments.stream().map(a -> documentMapper.toArgumentResponse(a, counts.getOrDefault(a.getArgumentId(), Map.of()))).toList(),
                hasOlder,
                hasNewer
        );
    }

    private int resolveParticipantCount(Integer debateId, String status) {
        if ("LIVE".equals(status) && debateCacheService.isParticipantsCached(debateId)) {
            int count = debateCacheService.getCachedParticipantCount(debateId);
            if (count > 0) return count;
        }
        return (int) participantDocumentService.countAcceptedParticipants(debateId);
    }
}
