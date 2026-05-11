package com.founder.debateapp.service.query;

import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ParticipantDocumentService;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateQueryService {

    private final SessionService sessionService;
    private final DebateDocumentHelper helper;
    private final ParticipantDocumentService participantDocumentService;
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

    private int resolveParticipantCount(Integer debateId, String status) {
        if ("LIVE".equals(status) && debateCacheService.isParticipantsCached(debateId)) {
            int count = debateCacheService.getCachedParticipantCount(debateId);
            if (count > 0) return count;
        }
        return (int) participantDocumentService.countAcceptedParticipants(debateId);
    }
}
