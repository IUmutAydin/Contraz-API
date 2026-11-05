package com.founder.debateservice.service.query;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.dto.response.debate.ArgumentPageResponse;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.mongo.SocialRelationMongoRepository;
import com.founder.debateservice.service.core.vote.MvpVoteService;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ArgumentService;
import com.founder.debateservice.service.document.ParticipantDocumentService;
import com.founder.debateservice.service.document.SessionService;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class DebateQueryService {

    private final SessionService sessionService;
    private final DebateDocumentHelper helper;
    private final ArgumentService argumentService;
    private final ParticipantDocumentService participantDocumentService;
    private final MvpVoteService mvpVoteService;
    private final DebateLiveCacheService liveCacheService;
    private final DebateMvpVoteCacheService mvpVoteCacheService;
    private final DebateParticipantCacheService participantCacheService;
    private final DebateVoteCacheService voteCacheService;
    private final DebateOutcomeRepository outcomeRepository;
    private final DocumentMapper documentMapper;
    private final DebateMapper debateMapper;
    private final SocialRelationMongoRepository socialRelationRepository;

    public Page<DebateListResponse> list(DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                          List<String> tags, String search, Integer creatorId, Integer clubId,
                                          Integer requesterId, Pageable pageable) {
        return list(status, visibility, format, tags, search, creatorId, clubId,
                blockedUserIds(requesterId), pageable);
    }

    private Page<DebateListResponse> list(DebateStatus status, DebateVisibility visibility, DebateFormat format,
                                           List<String> tags, String search, Integer creatorId, Integer clubId,
                                           Set<Integer> blockedUserIds, Pageable pageable) {
        var page = sessionService.search(creatorId, clubId, status, visibility, format, tags, search, true,
                blockedUserIds, pageable);
        return mapListPage(page);
    }

    private Page<DebateListResponse> mapListPage(Page<DebateSessionDocument> page) {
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

    public Page<DebateListResponse> listParticipated(Integer userId, Integer requesterId, Pageable pageable) {
        return listParticipated(userId, blockedUserIds(requesterId), pageable);
    }

    private Page<DebateListResponse> listParticipated(Integer userId, Set<Integer> blockedUserIds, Pageable pageable) {
        var debateIds = participantDocumentService.findDebateIdsByParticipantUserId(userId);
        if (debateIds.isEmpty()) {
            return new PageImpl<>(List.of(), pageable, 0);
        }
        var page = sessionService.findByIds(debateIds, true, blockedUserIds, pageable);
        return mapListPage(page);
    }

    public DebateDetailResponse detail(Integer debateId, Integer userId) {
        var doc = helper.findForRoomRead(debateId, userId);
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

        if ("LIVE".equals(doc.getStatus())) {
            var mvpVotes = mvpVoteCacheService.getCachedMvpVotes(debateId);
            if (mvpVotes != null) {
                outcome = outcome == null
                        ? DebateDetailResponse.Outcome.builder().mvpVotes(mvpVotes).build()
                        : outcome.withMvpVotes(mvpVotes);
            }
        }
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
        return outcomeRepository.findByDebateId(debateId)
                .map(debateMapper::toVoteCountResponse)
                .orElseGet(() -> VoteCountResponse.builder().build());
    }

    public List<MvpVoteResult> mvpVotes(Integer debateId, Integer userId) {
        var session = helper.findForRead(debateId, userId);
        if ("LIVE".equals(session.getStatus())) {
            var cachedVotes = mvpVoteCacheService.getCachedMvpVotes(debateId);
            return cachedVotes == null ? List.of() : cachedVotes;
        }
        return mvpVoteService.getResults(debateId);
    }

    public List<DebateListResponse> liveDebates(DebateFormat format, DebateVisibility visibility,
                                                 List<String> tags, String search, Integer requesterId) {
        return liveCacheService.getLiveDebatesList(format, visibility, tags, search,
                blockedUserIds(requesterId));
    }

    private Set<Integer> blockedUserIds(Integer requesterId) {
        return requesterId == null ? Set.of() : socialRelationRepository.findBlockedUserIds(requesterId);
    }

    public Page<ParticipantResponse> participants(Integer debateId, Integer userId,
                                                     ParticipantStatus status, List<ParticipantRole> roles, ParticipantSide side,
                                                     Pageable pageable) {
        helper.ensureRoomReadAccess(debateId, userId);
        if (participantCacheService.isParticipantsCached(debateId)) {
            return participantCacheService.getLiveParticipants(debateId, status, roles, side, pageable);
        }
        return participantDocumentService.getParticipantsPaginated(debateId, status, roles, side, pageable);
    }

    public ArgumentPageResponse arguments(Integer debateId, Integer userId, String cursor, String direction, int limit) {
        helper.ensureReadAccess(debateId, userId);
        return argumentService.getArguments(debateId, userId, cursor, direction, limit);
    }
}
