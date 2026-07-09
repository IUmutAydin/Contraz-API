package com.founder.debateapp.service.query;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.ParticipantDocumentService;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.redis.DebateLiveCacheService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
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
    private final VoteService voteService;
    private final DebateLiveCacheService liveCacheService;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final DebateOutcomeRepository outcomeRepository;
    private final DocumentMapper documentMapper;
    private final DebateMapper debateMapper;

    public Page<DebateListResponse> list(DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                          List<String> tags, String search, Integer creatorId, Pageable pageable) {
        var page = sessionService.search(creatorId, status, visibility, format, tags, search, true, pageable);
        var debateIds = page.getContent().stream().map(d -> d.getDebateId()).toList();
        var participantCounts = participantDocumentService.countAcceptedParticipantsBatch(debateIds);
        var sideCounts = participantDocumentService.countAcceptedSideParticipantsBatch(debateIds);
        return page.map(doc -> {
            int debateId = doc.getDebateId();
            int pc = participantCounts.getOrDefault(debateId, 0);
            int sc = sideCounts.getOrDefault(debateId, 0);
            return documentMapper.toListResponse(doc, pc, sc);
        });
    }

    public Page<DebateListResponse> listParticipated(Integer userId, Pageable pageable) {
        var debateIds = participantDocumentService.findDebateIdsByParticipantUserId(userId);
        if (debateIds.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        var page = sessionService.findByIds(debateIds, true, pageable);
        var ids = page.getContent().stream().map(DebateSessionDocument::getDebateId).toList();
        var participantCounts = participantDocumentService.countAcceptedParticipantsBatch(ids);
        var sideCounts = participantDocumentService.countAcceptedSideParticipantsBatch(ids);
        return page.map(doc -> {
            int debateId = doc.getDebateId();
            int pc = participantCounts.getOrDefault(debateId, 0);
            int sc = sideCounts.getOrDefault(debateId, 0);
            return documentMapper.toListResponse(doc, pc, sc);
        });
    }

    public DebateDetailResponse detail(Integer debateId, Integer userId) {
        var doc = helper.findForRead(debateId, userId);
        int participantCount;
        int sideCount;
        if ("LIVE".equals(doc.getStatus()) && participantCacheService.isParticipantsCached(debateId)) {
            participantCount = participantCacheService.getCachedParticipantCount(debateId);
            sideCount = participantCacheService.getCachedSideCount(debateId);
        } else {
            participantCount = (int) participantDocumentService.countAcceptedParticipants(debateId);
            sideCount = (int) participantDocumentService.countAcceptedSideParticipants(debateId);
        }
        DebateDetailResponse response = documentMapper.toDetailResponse(doc, participantCount, sideCount);

        var outcome = outcomeRepository.findByDebateId(debateId)
                .map(debateMapper::toOutcome)
                .orElse(null);

        return response.withOutcome(outcome);
    }

    public VoteCountResponse votes(Integer debateId, Integer userId) {
        var session = helper.findForRead(debateId, userId);
        if ("LIVE".equals(session.getStatus())) {
            var cached = voteCacheService.getCachedVoteCounts(debateId);
            if (cached != null) {
                return cached;
            }
        }
        return voteService.getVoteCounts(debateId);
    }

    public List<DebateListResponse> liveDebates(DebateFormat format, DebateVisibility visibility,
                                                List<String> tags, String search) {
        return liveCacheService.getLiveDebatesList(format, visibility, tags, search);
    }

    public Page<ParticipantResponse> participants(Integer debateId, Integer userId,
                                                     ParticipantStatus status, ParticipantRole role, ParticipantSide side,
                                                     Pageable pageable) {
        helper.ensureReadAccess(debateId, userId);
        if (participantCacheService.isParticipantsCached(debateId)) {
            return participantCacheService.getLiveParticipants(debateId, status, role, side, pageable);
        }
        return participantDocumentService.getParticipantsPaginated(debateId, status, role, side, pageable);
    }

    public ArgumentPageResponse arguments(Integer debateId, Integer userId, String cursor, String direction, int limit) {
        helper.ensureReadAccess(debateId, userId);
        return argumentService.getArguments(debateId, cursor, direction, limit);
    }

}
