package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.dto.response.debate.ArgumentPageResponse;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateOutcome;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.entity.debate.ResultType;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.mapper.debate.DebateMapper;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.debate.DebateOutcomeRepository;
import com.founder.debateservice.repository.mongo.SocialRelationMongoRepository;
import com.founder.debateservice.service.core.vote.MvpVoteService;
import com.founder.debateservice.service.document.ArgumentService;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ParticipantDocumentService;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.document.SessionService;
import com.founder.debateservice.service.query.DebateQueryService;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DebateQueryServiceTest {

    @Mock private SessionService sessionService;
    @Mock private DebateDocumentHelper helper;
    @Mock private ArgumentService argumentService;
    @Mock private ParticipantDocumentService participantDocumentService;
    @Mock private ReactionService reactionService;
    @Mock private ReactionCacheService reactionCacheService;
    @Mock private MvpVoteService mvpVoteService;
    @Mock private DebateLiveCacheService liveCacheService;
    @Mock private DebateMvpVoteCacheService mvpVoteCacheService;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateVoteCacheService voteCacheService;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateMapper debateMapper;
    @Mock private CacheMapper cacheMapper;
    @Mock private SocialRelationMongoRepository socialRelationRepository;

    @InjectMocks
    private DebateQueryService debateQueryService;

    @Test
    void votes_liveDebateCacheHit_shouldReturnCachedVotes() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(helper.findForRead(1, 10)).thenReturn(session);
        var cached = VoteCountResponse.builder().forVotes(15).againstVotes(10).totalVotes(25).build();
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(cached);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(cached);
    }

    @Test
    void votes_liveDebateCacheMiss_shouldReadOutcome() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(helper.findForRead(1, 10)).thenReturn(session);
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(null);
        var outcome = DebateOutcome.builder()
                .forVotes(5)
                .againstVotes(3)
                .totalVotesCast(8)
                .build();
        var liveVotes = VoteCountResponse.builder().forVotes(5).againstVotes(3).totalVotes(8).build();
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(outcome));
        when(debateMapper.toVoteCountResponse(outcome)).thenReturn(liveVotes);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(liveVotes);
        verify(debateMapper).toVoteCountResponse(outcome);
    }

    @Test
    void votes_nonLiveDebate_shouldReadOutcome() {
        var session = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        when(helper.findForRead(1, 10)).thenReturn(session);
        var outcome = DebateOutcome.builder()
                .forVotes(20)
                .againstVotes(8)
                .totalVotesCast(28)
                .build();
        var completedVotes = VoteCountResponse.builder().forVotes(20).againstVotes(8).totalVotes(28).build();
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(outcome));
        when(debateMapper.toVoteCountResponse(outcome)).thenReturn(completedVotes);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(completedVotes);
        verify(debateMapper).toVoteCountResponse(outcome);
        verify(voteCacheService, never()).getCachedVoteCounts(anyInt());
    }

    @Test
    void liveDebates_shouldReturnFromCache() {
        var listResponse = DebateListResponse.builder().debateId(1).title("Live Debate").participantCount(42).build();
        when(liveCacheService.getLiveDebatesList(null, null, null, null, Set.of())).thenReturn(List.of(listResponse));

        var result = debateQueryService.liveDebates(null, null, null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).debateId()).isEqualTo(1);
    }

    @Test
    void liveDebates_noParticipantCache_shouldReturnNullCount() {
        var listResponse = DebateListResponse.builder().debateId(2).title("No Cache").participantCount(null).build();
        when(liveCacheService.getLiveDebatesList(null, null, null, null, Set.of())).thenReturn(List.of(listResponse));

        var result = debateQueryService.liveDebates(null, null, null, null, null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).participantCount()).isNull();
    }

    @Test
    void liveDebates_requesterWithBlockedCreator_shouldPassBlockedIdsToCache() {
        when(socialRelationRepository.findBlockedUserIds(42)).thenReturn(Set.of(99));
        when(liveCacheService.getLiveDebatesList(null, null, null, null, Set.of(99)))
                .thenReturn(List.of());

        var result = debateQueryService.liveDebates(null, null, null, null, 42);

        assertThat(result).isEmpty();
        verify(liveCacheService).getLiveDebatesList(null, null, null, null, Set.of(99));
    }

    @Test
    void detail_debateFoundWithOutcome_shouldReturnFullDetail() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .status("COMPLETED")
                .build();
        when(helper.findForRoomRead(1, 10)).thenReturn(session);
        when(participantCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(1)).thenReturn(30L);
        when(participantDocumentService.countAcceptedSideParticipants(1)).thenReturn(20L);

        var response = DebateDetailResponse.builder()
                .id(1)
                .title("Test Debate")
                .status("COMPLETED")
                .build();
        when(documentMapper.toDetailResponse(session, 30, 20)).thenReturn(response);

        var outcomeEntity = DebateOutcome.builder()
                .id(1)
                .winningSide(ParticipantSide.FOR)
                .resultType(ResultType.WINNER)
                .totalVotesCast(100)
                .forVotes(60)
                .againstVotes(40)
                .mvpVotes(List.of(MvpVoteResult.builder().userId(20).voteCount(7).build()))
                .decidedAt(Instant.parse("2025-01-01T02:00:00Z"))
                .build();
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(outcomeEntity));
        var outcomeResponse = DebateDetailResponse.Outcome.builder()
                .winningSide("FOR").resultType("WINNER").totalVotesCast(100)
                .mvpVotes(outcomeEntity.getMvpVotes()).build();
        when(debateMapper.toOutcome(outcomeEntity)).thenReturn(outcomeResponse);

        var result = debateQueryService.detail(1, 10);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(1);
        assertThat(result.outcome()).isNotNull();
        assertThat(result.outcome().winningSide()).isEqualTo("FOR");
        assertThat(result.outcome().resultType()).isEqualTo("WINNER");
        assertThat(result.outcome().totalVotesCast()).isEqualTo(100);
        assertThat(result.outcome().mvpVotes()).isSameAs(outcomeEntity.getMvpVotes());
    }

    @Test
    void detail_debateFoundWithoutOutcome_shouldReturnDetailWithNullOutcome() {
        var session = DebateSessionDocument.builder()
                .debateId(2)
                .status("LIVE")
                .build();
        when(helper.findForRoomRead(2, 10)).thenReturn(session);
        when(participantCacheService.isParticipantsCached(2)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(2)).thenReturn(5L);
        when(participantDocumentService.countAcceptedSideParticipants(2)).thenReturn(3L);

        var response = DebateDetailResponse.builder()
                .id(2)
                .title("Live Debate")
                .status("LIVE")
                .build();
        when(documentMapper.toDetailResponse(session, 5, 3)).thenReturn(response);
        when(outcomeRepository.findByDebateId(2)).thenReturn(Optional.empty());
        when(mvpVoteCacheService.getCachedMvpVotes(2)).thenReturn(null);

        var result = debateQueryService.detail(2, 10);

        assertThat(result).isNotNull();
        assertThat(result.outcome()).isNull();
    }

    @Test
    void detail_liveDebateWithParticipantCache_shouldUseCacheCount() {
        var session = DebateSessionDocument.builder()
                .debateId(3)
                .status("LIVE")
                .build();
        when(helper.findForRoomRead(3, 10)).thenReturn(session);
        when(participantCacheService.isParticipantsCached(3)).thenReturn(true);
        when(participantCacheService.getCachedParticipantCount(3)).thenReturn(15);
        when(participantCacheService.getCachedSideCount(3)).thenReturn(10);

        var response = DebateDetailResponse.builder()
                .id(3)
                .status("LIVE")
                .build();
        when(documentMapper.toDetailResponse(session, 15, 10)).thenReturn(response);
        when(outcomeRepository.findByDebateId(3)).thenReturn(Optional.empty());

        var result = debateQueryService.detail(3, 10);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(3);
        verify(participantDocumentService, never()).countAcceptedParticipants(anyInt());
        verify(participantDocumentService, never()).countAcceptedSideParticipants(anyInt());
    }

    @Test
    void detail_liveDebateWithMvpCache_shouldAddMvpResultsToOutcome() {
        var session = DebateSessionDocument.builder()
                .debateId(4)
                .status("LIVE")
                .build();
        var response = DebateDetailResponse.builder().id(4).status("LIVE").build();
        var mvpResults = List.of(MvpVoteResult.builder().userId(20).voteCount(3).build());
        when(helper.findForRoomRead(4, 10)).thenReturn(session);
        when(participantCacheService.isParticipantsCached(4)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(4)).thenReturn(5L);
        when(participantDocumentService.countAcceptedSideParticipants(4)).thenReturn(3L);
        when(documentMapper.toDetailResponse(session, 5, 3)).thenReturn(response);
        when(outcomeRepository.findByDebateId(4)).thenReturn(Optional.empty());
        when(mvpVoteCacheService.getCachedMvpVotes(4)).thenReturn(mvpResults);

        var result = debateQueryService.detail(4, 10);

        assertThat(result.outcome()).isNotNull();
        assertThat(result.outcome().mvpVotes()).isSameAs(mvpResults);
    }

    @Test
    void detail_liveDebateWithExistingOutcome_shouldPreferMvpCacheResults() {
        var session = DebateSessionDocument.builder()
                .debateId(5)
                .status("LIVE")
                .build();
        var response = DebateDetailResponse.builder().id(5).status("LIVE").build();
        var persistedResults = List.of(MvpVoteResult.builder().userId(20).voteCount(2).build());
        var cachedResults = List.of(MvpVoteResult.builder().userId(30).voteCount(5).build());
        var outcome = DebateOutcome.builder().mvpVotes(persistedResults).build();
        var outcomeResponse = DebateDetailResponse.Outcome.builder().mvpVotes(persistedResults).build();
        when(helper.findForRoomRead(5, 10)).thenReturn(session);
        when(participantCacheService.isParticipantsCached(5)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(5)).thenReturn(5L);
        when(participantDocumentService.countAcceptedSideParticipants(5)).thenReturn(3L);
        when(documentMapper.toDetailResponse(session, 5, 3)).thenReturn(response);
        when(outcomeRepository.findByDebateId(5)).thenReturn(Optional.of(outcome));
        when(debateMapper.toOutcome(outcome)).thenReturn(outcomeResponse);
        when(mvpVoteCacheService.getCachedMvpVotes(5)).thenReturn(cachedResults);

        var result = debateQueryService.detail(5, 10);

        assertThat(result.outcome().mvpVotes()).isSameAs(cachedResults);
    }

    @Test
    void mvpVotes_liveDebate_shouldReturnCachedResults() {
        var session = DebateSessionDocument.builder().debateId(6).status("LIVE").build();
        var cachedResults = List.of(MvpVoteResult.builder().userId(20).voteCount(2).build());
        when(helper.findForRead(6, 10)).thenReturn(session);
        when(mvpVoteCacheService.getCachedMvpVotes(6)).thenReturn(cachedResults);

        var result = debateQueryService.mvpVotes(6, 10);

        assertThat(result).isSameAs(cachedResults);
        verify(mvpVoteService, never()).getResults(anyInt());
    }

    @Test
    void mvpVotes_liveDebateCacheMiss_shouldReturnEmptyList() {
        var session = DebateSessionDocument.builder().debateId(8).status("LIVE").build();
        when(helper.findForRead(8, 10)).thenReturn(session);
        when(mvpVoteCacheService.getCachedMvpVotes(8)).thenReturn(null);

        var result = debateQueryService.mvpVotes(8, 10);

        assertThat(result).isEmpty();
        verify(mvpVoteService, never()).getResults(anyInt());
    }

    @Test
    void mvpVotes_completedDebate_shouldReturnPersistedResults() {
        var session = DebateSessionDocument.builder().debateId(7).status("COMPLETED").build();
        var persistedResults = List.of(MvpVoteResult.builder().userId(20).voteCount(4).build());
        when(helper.findForRead(7, 10)).thenReturn(session);
        when(mvpVoteService.getResults(7)).thenReturn(persistedResults);

        var result = debateQueryService.mvpVotes(7, 10);

        assertThat(result).isSameAs(persistedResults);
        verify(mvpVoteCacheService, never()).getCachedMvpVotes(anyInt());
    }


    @Test
    void votes_scheduledDebate_withoutOutcome_shouldReturnZeroCounts() {
        var session = DebateSessionDocument.builder().debateId(5).status("SCHEDULED").build();
        when(helper.findForRead(5, 10)).thenReturn(session);
        var result = debateQueryService.votes(5, 10);

        assertThat(result.forVotes()).isZero();
        assertThat(result.againstVotes()).isZero();
        assertThat(result.totalVotes()).isZero();
        verify(outcomeRepository).findByDebateId(5);
        verify(voteCacheService, never()).getCachedVoteCounts(anyInt());
    }

    @Test
    void list_withFilters_shouldDelegateToSessionService() {
        var pageable = PageRequest.of(0, 10);
        var tags = List.of("science", "tech");
        var doc = DebateSessionDocument.builder().debateId(1).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, DebateStatus.DRAFT, DebateVisibility.PUBLIC, DebateFormat.ONE_VS_ONE, tags, "search", true, Set.of(), pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 5));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 3));
        var response = DebateListResponse.builder().debateId(1).build();
        when(documentMapper.toListResponse(doc, 5, 3)).thenReturn(response);

        var result = debateQueryService.list(DebateStatus.DRAFT, DebateVisibility.PUBLIC, DebateFormat.ONE_VS_ONE, tags, "search", null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(sessionService).search(null, null, DebateStatus.DRAFT, DebateVisibility.PUBLIC, DebateFormat.ONE_VS_ONE, tags, "search", true, Set.of(), pageable);
    }

    @Test
    void list_liveDebate_shouldUseBatchMongoCount() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, null, null, null, null, true, Set.of(), pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 3));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 2));
        var response = DebateListResponse.builder().debateId(1).participantCount(3).sideCount(2).build();
        when(documentMapper.toListResponse(doc, 3, 2)).thenReturn(response);

        var result = debateQueryService.list(null, null, null, null, null, null, null, null, pageable);

        assertThat(result.getContent().get(0).participantCount()).isEqualTo(3);
        assertThat(result.getContent().get(0).sideCount()).isEqualTo(2);
        verify(participantCacheService, never()).getCachedParticipantCount(anyInt());
        verify(participantCacheService, never()).getCachedSideCount(anyInt());
        verify(participantCacheService, never()).isParticipantsCached(anyInt());
    }

    @Test
    void list_completedDebate_shouldUseBatchMongoCount() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, null, null, null, null, true, Set.of(), pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 3));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 2));
        var response = DebateListResponse.builder().debateId(1).participantCount(3).sideCount(2).build();
        when(documentMapper.toListResponse(doc, 3, 2)).thenReturn(response);

        var result = debateQueryService.list(null, null, null, null, null, null, null, null, pageable);

        assertThat(result.getContent().get(0).participantCount()).isEqualTo(3);
        assertThat(result.getContent().get(0).sideCount()).isEqualTo(2);
        verify(participantCacheService, never()).isParticipantsCached(anyInt());
    }

    @Test
    void list_withFormatFilter_shouldDelegate() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, null, DebateFormat.FREE_FOR_ALL, null, null, true, Set.of(), pageable)).thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 5));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 3));
        when(documentMapper.toListResponse(doc, 5, 3)).thenReturn(DebateListResponse.builder().debateId(1).build());

        var result = debateQueryService.list(null, null, DebateFormat.FREE_FOR_ALL, null, null, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(sessionService).search(null, null, null, null, DebateFormat.FREE_FOR_ALL, null, null, true, Set.of(), pageable);
    }

    @Test
    void list_withVisibilityFilter_shouldDelegate() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, DebateVisibility.INVITE_ONLY, null, null, null, true, Set.of(), pageable)).thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 2));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 1));
        when(documentMapper.toListResponse(doc, 2, 1)).thenReturn(DebateListResponse.builder().debateId(1).build());

        debateQueryService.list(null, DebateVisibility.INVITE_ONLY, null, null, null, null, null, null, pageable);

        verify(sessionService).search(null, null, null, DebateVisibility.INVITE_ONLY, null, null, null, true, Set.of(), pageable);
    }

    @Test
    void list_multiDebate_shouldBatchCountAll() {
        var pageable = PageRequest.of(0, 10);
        var doc1 = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        var doc2 = DebateSessionDocument.builder().debateId(2).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc1, doc2), pageable, 2);
        when(sessionService.search(null, null, null, null, null, null, null, true, Set.of(), pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1, 2)))
                .thenReturn(Map.of(1, 3, 2, 7));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1, 2)))
                .thenReturn(Map.of(1, 2, 2, 4));
        when(documentMapper.toListResponse(doc1, 3, 2)).thenReturn(DebateListResponse.builder().debateId(1).participantCount(3).sideCount(2).build());
        when(documentMapper.toListResponse(doc2, 7, 4)).thenReturn(DebateListResponse.builder().debateId(2).participantCount(7).sideCount(4).build());

        var result = debateQueryService.list(null, null, null, null, null, null, null, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).participantCount()).isEqualTo(3);
        assertThat(result.getContent().get(0).sideCount()).isEqualTo(2);
        assertThat(result.getContent().get(1).participantCount()).isEqualTo(7);
        assertThat(result.getContent().get(1).sideCount()).isEqualTo(4);
        verify(participantDocumentService).countAcceptedParticipantsBatch(List.of(1, 2));
        verify(participantDocumentService).countAcceptedSideParticipantsBatch(List.of(1, 2));
        verify(participantDocumentService, never()).countAcceptedParticipants(anyInt());
        verify(participantDocumentService, never()).countAcceptedSideParticipants(anyInt());
    }

    @Test
    void list_emptyBatch_shouldReturnEmptyMap() {
        var pageable = PageRequest.of(0, 10);
        var docPage = new PageImpl<DebateSessionDocument>(List.of(), pageable, 0);
        when(sessionService.search(null, null, null, null, null, null, null, true, Set.of(), pageable))
                .thenReturn(docPage);

        var result = debateQueryService.list(null, null, null, null, null, null, null, null, pageable);

        assertThat(result.getContent()).isEmpty();
        verify(participantDocumentService).countAcceptedParticipantsBatch(List.of());
        verify(participantDocumentService).countAcceptedSideParticipantsBatch(List.of());
    }

    @Test
    void arguments_noCursor_shouldDelegateToArgumentService() {
        var expected = new ArgumentPageResponse(List.of(), false, false);
        when(argumentService.getArguments(1, 10, null, null, 10)).thenReturn(expected);

        var result = debateQueryService.arguments(1, 10, null, null, 10);

        assertThat(result).isEqualTo(expected);
        verify(argumentService).getArguments(1, 10, null, null, 10);
    }

    @Test
    void arguments_withCursor_shouldDelegateToArgumentService() {
        var expected = new ArgumentPageResponse(List.of(), true, false);
        when(argumentService.getArguments(1, 10, "cursor-1", "BEFORE", 10)).thenReturn(expected);

        var result = debateQueryService.arguments(1, 10, "cursor-1", "BEFORE", 10);

        assertThat(result).isEqualTo(expected);
        verify(argumentService).getArguments(1, 10, "cursor-1", "BEFORE", 10);
    }

    @Test
    void participants_liveDebate_shouldReadFromRedis() {
        var pageable = PageRequest.of(0, 10);
        var redisPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);

        when(participantCacheService.isParticipantsCached(1)).thenReturn(true);
        when(participantCacheService.getLiveParticipants(1, null, null, null, pageable)).thenReturn(redisPage);

        var result = debateQueryService.participants(1, 10, null, null, null, pageable);

        assertThat(result).isNotNull();
        verify(helper).ensureRoomReadAccess(1, 10);
        verify(participantCacheService).getLiveParticipants(1, null, null, null, pageable);
        verify(participantDocumentService, never()).getParticipantsPaginated(anyInt(), any(), any(), any(), any());
    }

    @Test
    void participants_completedDebate_shouldReadFromMongo() {
        var pageable = PageRequest.of(0, 10);
        var mongoPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);

        when(participantCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.getParticipantsPaginated(1, null, null, null, pageable)).thenReturn(mongoPage);

        var result = debateQueryService.participants(1, 10, null, null, null, pageable);

        assertThat(result).isNotNull();
        verify(helper).ensureRoomReadAccess(1, 10);
        verify(participantDocumentService).getParticipantsPaginated(1, null, null, null, pageable);
        verify(participantCacheService, never()).getLiveParticipants(anyInt(), any(), any(), any(), any());
    }

    @Test
    void liveDebates_withFilters_shouldPassToCache() {
        var tags = List.of("tech");
        when(liveCacheService.getLiveDebatesList(DebateFormat.TEAM, DebateVisibility.PUBLIC, tags, "search", Set.of()))
                .thenReturn(List.of());

        debateQueryService.liveDebates(DebateFormat.TEAM, DebateVisibility.PUBLIC, tags, "search", null);

        verify(liveCacheService).getLiveDebatesList(DebateFormat.TEAM, DebateVisibility.PUBLIC, tags, "search", Set.of());
    }

    @Test
    void participants_liveWithAllFilters_shouldPassToRedis() {
        var pageable = PageRequest.of(0, 10);
        var redisPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);
        when(participantCacheService.isParticipantsCached(1)).thenReturn(true);
        when(participantCacheService.getLiveParticipants(1, ParticipantStatus.ACCEPTED, List.of(ParticipantRole.MODERATOR), ParticipantSide.FOR, pageable)).thenReturn(redisPage);

        debateQueryService.participants(1, 10, ParticipantStatus.ACCEPTED, List.of(ParticipantRole.MODERATOR), ParticipantSide.FOR, pageable);

        verify(helper).ensureRoomReadAccess(1, 10);
        verify(participantCacheService).getLiveParticipants(1, ParticipantStatus.ACCEPTED, List.of(ParticipantRole.MODERATOR), ParticipantSide.FOR, pageable);
    }

    @Test
    void participants_mongoWithStatusFilter_shouldPassFilter() {
        var pageable = PageRequest.of(0, 10);
        var mongoPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);
        when(participantCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.getParticipantsPaginated(1, ParticipantStatus.KICKED, null, null, pageable)).thenReturn(mongoPage);

        debateQueryService.participants(1, 10, ParticipantStatus.KICKED, null, null, pageable);

        verify(helper).ensureRoomReadAccess(1, 10);
        verify(participantDocumentService).getParticipantsPaginated(1, ParticipantStatus.KICKED, null, null, pageable);
    }

    @Test
    void participants_mongoWithRoleAndSideFilter_shouldPassBoth() {
        var pageable = PageRequest.of(0, 10);
        var mongoPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);
        when(participantCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.getParticipantsPaginated(1, null, List.of(ParticipantRole.CREATOR), ParticipantSide.FOR, pageable)).thenReturn(mongoPage);

        debateQueryService.participants(1, 10, null, List.of(ParticipantRole.CREATOR), ParticipantSide.FOR, pageable);

        verify(helper).ensureRoomReadAccess(1, 10);
        verify(participantDocumentService).getParticipantsPaginated(1, null, List.of(ParticipantRole.CREATOR), ParticipantSide.FOR, pageable);
    }

    @Test
    void list_withCreatorId_shouldDelegate() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(5, null, null, null, null, null, null, true, Set.of(), pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 5));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 3));
        var response = DebateListResponse.builder().debateId(1).build();
        when(documentMapper.toListResponse(doc, 5, 3)).thenReturn(response);

        var result = debateQueryService.list(null, null, null, null, null, 5, null, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(sessionService).search(5, null, null, null, null, null, null, true, Set.of(), pageable);
    }

    @Test
    void list_withClubId_shouldDelegate() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, 7, null, null, null, null, null, true, Set.of(), pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 0));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1))).thenReturn(Map.of(1, 0));
        when(documentMapper.toListResponse(doc, 0, 0)).thenReturn(DebateListResponse.builder().debateId(1).build());

        var result = debateQueryService.list(null, null, null, null, null, null, 7, null, pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(sessionService).search(null, 7, null, null, null, null, null, true, Set.of(), pageable);
    }

    @Test
    void listParticipated_withEmptyResult_returnsEmptyPage() {
        var pageable = PageRequest.of(0, 10);
        when(participantDocumentService.findDebateIdsByParticipantUserId(99)).thenReturn(List.of());

        var result = debateQueryService.listParticipated(99, null, pageable);

        assertThat(result.getContent()).isEmpty();
        assertThat(result.getTotalElements()).isZero();
        verify(sessionService, never()).findByIds(any(), anyBoolean(), any(), any());
    }

    @Test
    void listParticipated_withResults_delegatesAndEnriches() {
        var pageable = PageRequest.of(0, 10);
        var doc1 = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        var doc2 = DebateSessionDocument.builder().debateId(2).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc1, doc2), pageable, 2);

        when(participantDocumentService.findDebateIdsByParticipantUserId(1)).thenReturn(List.of(1, 2));
        when(sessionService.findByIds(List.of(1, 2), true, Set.of(), pageable)).thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipantsBatch(List.of(1, 2)))
                .thenReturn(Map.of(1, 3, 2, 7));
        when(participantDocumentService.countAcceptedSideParticipantsBatch(List.of(1, 2)))
                .thenReturn(Map.of(1, 2, 2, 4));
        when(documentMapper.toListResponse(doc1, 3, 2)).thenReturn(DebateListResponse.builder().debateId(1).participantCount(3).sideCount(2).build());
        when(documentMapper.toListResponse(doc2, 7, 4)).thenReturn(DebateListResponse.builder().debateId(2).participantCount(7).sideCount(4).build());

        var result = debateQueryService.listParticipated(1, null, pageable);

        assertThat(result.getContent()).hasSize(2);
        assertThat(result.getContent().get(0).participantCount()).isEqualTo(3);
        assertThat(result.getContent().get(0).sideCount()).isEqualTo(2);
        assertThat(result.getContent().get(1).participantCount()).isEqualTo(7);
        assertThat(result.getContent().get(1).sideCount()).isEqualTo(4);
        verify(sessionService).findByIds(List.of(1, 2), true, Set.of(), pageable);
    }
}
