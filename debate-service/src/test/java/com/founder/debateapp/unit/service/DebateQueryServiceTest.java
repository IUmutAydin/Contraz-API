package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateArgumentDocument;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.SessionEmbed;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.DebateOutcome;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ResultType;
import com.founder.debateapp.mapper.CacheMapper;
import com.founder.debateapp.mapper.DebateMapper;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ParticipantDocumentService;
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.document.SessionService;
import com.founder.debateapp.service.query.DebateQueryService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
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

import static org.assertj.core.api.Assertions.assertThat;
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
    @Mock private VoteService voteService;
    @Mock private DebateCacheService debateCacheService;
    @Mock private DebateOutcomeRepository outcomeRepository;
    @Mock private DocumentMapper documentMapper;
    @Mock private DebateMapper debateMapper;
    @Mock private CacheMapper cacheMapper;

    @InjectMocks
    private DebateQueryService debateQueryService;

    @Test
    void votes_liveDebateCacheHit_shouldReturnCachedVotes() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(helper.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
        var cached = new VoteCountResponse(15, 10, 25);
        when(debateCacheService.getCachedVoteCounts(1)).thenReturn(cached);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(cached);
        verify(voteService, never()).getVoteCounts(anyInt());
    }

    @Test
    void votes_liveDebateCacheMiss_shouldCallVoteService() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(helper.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
        when(debateCacheService.getCachedVoteCounts(1)).thenReturn(null);
        var liveVotes = new VoteCountResponse(5, 3, 8);
        when(voteService.getVoteCounts(1)).thenReturn(liveVotes);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(liveVotes);
        verify(voteService).getVoteCounts(1);
    }

    @Test
    void votes_nonLiveDebate_shouldCallVoteServiceDirectly() {
        var session = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        when(helper.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
        var completedVotes = new VoteCountResponse(20, 8, 28);
        when(voteService.getVoteCounts(1)).thenReturn(completedVotes);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(completedVotes);
        verify(voteService).getVoteCounts(1);
        verify(debateCacheService, never()).getCachedVoteCounts(anyInt());
    }

    @Test
    void liveDebates_shouldReturnFromCache() {
        var cached = CachedLiveDebate.builder()
                .id("1")
                .title("Live Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags("science,tech")
                .creator(CachedLiveDebate.Creator.builder()
                        .userId(10).firstName("John").lastName("Doe").userName("johndoe").build())
                .scheduledAt("2025-01-01T00:00:00Z")
                .startedAt("2025-01-01T01:00:00Z")
                .durationMinutes(60)
                .createdAt("2025-01-01T00:00:00Z")
                .build();
        when(debateCacheService.getAllCachedLiveDebates()).thenReturn(List.of(cached));
        when(debateCacheService.isParticipantsCached(1)).thenReturn(true);
        when(debateCacheService.getCachedParticipantCount(1)).thenReturn(42);
        var listResponse = DebateListResponse.builder().debateId(1).title("Live Debate").participantCount(42).build();
        when(cacheMapper.toListResponse(cached)).thenReturn(listResponse);

        var result = debateQueryService.liveDebates();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).debateId()).isEqualTo(1);
        assertThat(result.get(0).title()).isEqualTo("Live Debate");
        assertThat(result.get(0).participantCount()).isEqualTo(42);
    }

    @Test
    void liveDebates_noParticipantCache_shouldReturnNullCount() {
        var cached = CachedLiveDebate.builder()
                .id("2")
                .title("No Cache")
                .status("LIVE")
                .format("TEAM")
                .visibility("PUBLIC")
                .creator(CachedLiveDebate.Creator.builder()
                        .userId(20).firstName("Jane").lastName("Smith").userName("janesmith").build())
                .build();
        when(debateCacheService.getAllCachedLiveDebates()).thenReturn(List.of(cached));
        when(debateCacheService.isParticipantsCached(2)).thenReturn(false);
        var listResponse = DebateListResponse.builder().debateId(2).title("No Cache").participantCount(null).build();
        when(cacheMapper.toListResponse(cached)).thenReturn(listResponse);

        var result = debateQueryService.liveDebates();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).debateId()).isEqualTo(2);
        assertThat(result.get(0).participantCount()).isNull();
    }

    @Test
    void detail_debateFoundWithOutcome_shouldReturnFullDetail() {
        var session = DebateSessionDocument.builder()
                .debateId(1)
                .status("COMPLETED")
                .build();
        when(helper.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
        when(debateCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(1)).thenReturn(30L);

        var response = DebateDetailResponse.builder()
                .id(1)
                .title("Test Debate")
                .status("COMPLETED")
                .build();
        when(documentMapper.toDetailResponse(session, 30)).thenReturn(response);

        var outcomeEntity = DebateOutcome.builder()
                .id(1)
                .winningSide(ParticipantSide.FOR)
                .resultType(ResultType.WINNER)
                .totalVotesCast(100)
                .forVotes(60)
                .againstVotes(40)
                .decidedAt(Instant.parse("2025-01-01T02:00:00Z"))
                .build();
        when(outcomeRepository.findByDebateId(1)).thenReturn(Optional.of(outcomeEntity));
        var outcomeResponse = DebateDetailResponse.Outcome.builder()
                .winningSide("FOR").resultType("WINNER").totalVotesCast(100).build();
        when(debateMapper.toOutcome(outcomeEntity)).thenReturn(outcomeResponse);

        var result = debateQueryService.detail(1, 10);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(1);
        assertThat(result.outcome()).isNotNull();
        assertThat(result.outcome().winningSide()).isEqualTo("FOR");
        assertThat(result.outcome().resultType()).isEqualTo("WINNER");
        assertThat(result.outcome().totalVotesCast()).isEqualTo(100);
    }

    @Test
    void detail_debateFoundWithoutOutcome_shouldReturnDetailWithNullOutcome() {
        var session = DebateSessionDocument.builder()
                .debateId(2)
                .status("LIVE")
                .build();
        when(helper.findByDebateIdWithReadAccess(2, 10)).thenReturn(session);
        when(debateCacheService.isParticipantsCached(2)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(2)).thenReturn(5L);

        var response = DebateDetailResponse.builder()
                .id(2)
                .title("Live Debate")
                .status("LIVE")
                .build();
        when(documentMapper.toDetailResponse(session, 5)).thenReturn(response);
        when(outcomeRepository.findByDebateId(2)).thenReturn(Optional.empty());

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
        when(helper.findByDebateIdWithReadAccess(3, 10)).thenReturn(session);
        when(debateCacheService.isParticipantsCached(3)).thenReturn(true);
        when(debateCacheService.getCachedParticipantCount(3)).thenReturn(15);

        var response = DebateDetailResponse.builder()
                .id(3)
                .status("LIVE")
                .build();
        when(documentMapper.toDetailResponse(session, 15)).thenReturn(response);
        when(outcomeRepository.findByDebateId(3)).thenReturn(Optional.empty());

        var result = debateQueryService.detail(3, 10);

        assertThat(result).isNotNull();
        assertThat(result.id()).isEqualTo(3);
        verify(participantDocumentService, never()).countAcceptedParticipants(anyInt());
    }

    @Test
    void votes_scheduledDebate_shouldCallVoteServiceDirectly() {
        var session = DebateSessionDocument.builder().debateId(5).status("SCHEDULED").build();
        when(helper.findByDebateIdWithReadAccess(5, 10)).thenReturn(session);
        var votes = new VoteCountResponse(0, 0, 0);
        when(voteService.getVoteCounts(5)).thenReturn(votes);

        var result = debateQueryService.votes(5, 10);

        assertThat(result).isEqualTo(votes);
        verify(debateCacheService, never()).getCachedVoteCounts(anyInt());
    }

    @Test
    void list_withFilters_shouldDelegateToSessionService() {
        var pageable = PageRequest.of(0, 10);
        var tags = List.of("science", "tech");
        var doc = DebateSessionDocument.builder().debateId(1).status("DRAFT").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search("DRAFT", "PUBLIC", "ONE_VS_ONE", tags, "search", true, pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipants(1)).thenReturn(5L);
        var response = DebateListResponse.builder().debateId(1).build();
        when(documentMapper.toListResponse(doc, 5)).thenReturn(response);

        var result = debateQueryService.list("DRAFT", "PUBLIC", "ONE_VS_ONE", tags, "search", pageable);

        assertThat(result.getContent()).hasSize(1);
        verify(sessionService).search("DRAFT", "PUBLIC", "ONE_VS_ONE", tags, "search", true, pageable);
    }

    @Test
    void list_liveDebate_cachedParticipants_shouldUseRedisCount() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, null, null, true, pageable))
                .thenReturn(docPage);
        when(debateCacheService.isParticipantsCached(1)).thenReturn(true);
        when(debateCacheService.getCachedParticipantCount(1)).thenReturn(5);
        var response = DebateListResponse.builder().debateId(1).participantCount(5).build();
        when(documentMapper.toListResponse(doc, 5)).thenReturn(response);

        var result = debateQueryService.list(null, null, null, null, null, pageable);

        assertThat(result.getContent().get(0).participantCount()).isEqualTo(5);
        verify(participantDocumentService, never()).countAcceptedParticipants(anyInt());
    }

    @Test
    void list_liveDebate_noCache_shouldUseMongoCount() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, null, null, true, pageable))
                .thenReturn(docPage);
        when(debateCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(1)).thenReturn(3L);
        var response = DebateListResponse.builder().debateId(1).participantCount(3).build();
        when(documentMapper.toListResponse(doc, 3)).thenReturn(response);

        var result = debateQueryService.list(null, null, null, null, null, pageable);

        assertThat(result.getContent().get(0).participantCount()).isEqualTo(3);
        verify(debateCacheService, never()).getCachedParticipantCount(anyInt());
    }

    @Test
    void list_completedDebate_shouldUseMongoCount() {
        var pageable = PageRequest.of(0, 10);
        var doc = DebateSessionDocument.builder().debateId(1).status("COMPLETED").build();
        var docPage = new PageImpl<>(List.of(doc), pageable, 1);
        when(sessionService.search(null, null, null, null, null, true, pageable))
                .thenReturn(docPage);
        when(participantDocumentService.countAcceptedParticipants(1)).thenReturn(3L);
        var response = DebateListResponse.builder().debateId(1).participantCount(3).build();
        when(documentMapper.toListResponse(doc, 3)).thenReturn(response);

        var result = debateQueryService.list(null, null, null, null, null, pageable);

        assertThat(result.getContent().get(0).participantCount()).isEqualTo(3);
        verify(debateCacheService, never()).isParticipantsCached(anyInt());
    }

    private DebateArgumentDocument buildArgDoc(String argId, Instant createdAt) {
        return DebateArgumentDocument.builder()
                .argumentId(argId)
                .session(SessionEmbed.builder().debateId(1).build())
                .user(UserEmbed.builder().userId(10).build())
                .content("content")
                .side("FOR")
                .createdAt(createdAt)
                .build();
    }

    private ArgumentResponse buildArgResponse(String argId) {
        return ArgumentResponse.builder()
                .argumentId(argId)
                .participantId(1)
                .user(new ArgumentResponse.UserInfo(10, "Test", "User", "testuser", null))
                .side("FOR")
                .content("content")
                .createdAt(Instant.now())
                .reactionCounts(Map.of())
                .build();
    }

    @Test
    void arguments_noCursor_shouldReturnRecent() {
        var now = Instant.now();
        var doc1 = buildArgDoc("arg-1", now.minusSeconds(10));
        var doc2 = buildArgDoc("arg-2", now);
        var r1 = buildArgResponse("arg-1");
        var r2 = buildArgResponse("arg-2");

        when(argumentService.findRecentArguments(1, 11)).thenReturn(List.of(doc1, doc2));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(eq(doc1), eq(Map.of()))).thenReturn(r1);
        when(documentMapper.toArgumentResponse(eq(doc2), eq(Map.of()))).thenReturn(r2);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false)))
                .thenReturn(new ArgumentPageResponse(List.of(r1, r2), false, false));

        var result = debateQueryService.arguments(1, 10, null, null, 10);

        assertThat(result.arguments()).hasSize(2);
        verify(argumentService).findRecentArguments(1, 11);
    }

    @Test
    void arguments_cursorBefore_shouldReturnOlder() {
        var cursorTime = Instant.now();
        var doc1 = buildArgDoc("arg-1", cursorTime.minusSeconds(60));
        var r1 = buildArgResponse("arg-1");
        var cursorArg = buildArgDoc("cursor-1", cursorTime);

        when(argumentService.findByArgumentIdOrThrow(1, "cursor-1")).thenReturn(cursorArg);
        when(argumentService.findArgumentsBefore(eq(1), eq(cursorTime), eq(11))).thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(eq(doc1), eq(Map.of()))).thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false)))
                .thenReturn(new ArgumentPageResponse(List.of(r1), false, false));

        var result = debateQueryService.arguments(1, 10, "cursor-1", "BEFORE", 10);

        assertThat(result.arguments()).hasSize(1);
        verify(argumentService).findArgumentsBefore(eq(1), eq(cursorTime), eq(11));
    }

    @Test
    void arguments_cursorAfter_shouldReturnNewer() {
        var cursorTime = Instant.now();
        var doc1 = buildArgDoc("arg-1", cursorTime.plusSeconds(60));
        var r1 = buildArgResponse("arg-1");
        var cursorArg = buildArgDoc("cursor-1", cursorTime);

        when(argumentService.findByArgumentIdOrThrow(1, "cursor-1")).thenReturn(cursorArg);
        when(argumentService.findArgumentsAfter(eq(1), eq(cursorTime), eq(11))).thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(eq(doc1), eq(Map.of()))).thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false)))
                .thenReturn(new ArgumentPageResponse(List.of(r1), false, false));

        var result = debateQueryService.arguments(1, 10, "cursor-1", "AFTER", 10);

        assertThat(result.arguments()).hasSize(1);
        verify(argumentService).findArgumentsAfter(eq(1), eq(cursorTime), eq(11));
    }

    @Test
    void arguments_liveDebate_shouldUseRedisCounts() {
        var now = Instant.now();
        var doc1 = buildArgDoc("arg-1", now);
        var r1 = buildArgResponse("arg-1");

        when(argumentService.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(true);
        when(reactionCacheService.getGroupedCounts(eq(1), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(eq(doc1), eq(Map.of()))).thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false)))
                .thenReturn(new ArgumentPageResponse(List.of(r1), false, false));

        debateQueryService.arguments(1, 10, null, null, 10);

        verify(reactionCacheService).getGroupedCounts(eq(1), anyList());
        verify(reactionService, never()).findReactionCountsByArgumentIds(anyInt(), anyList());
    }

    @Test
    void arguments_completedDebate_shouldUseMongoCounts() {
        var now = Instant.now();
        var doc1 = buildArgDoc("arg-1", now);
        var r1 = buildArgResponse("arg-1");

        when(argumentService.findRecentArguments(1, 11)).thenReturn(List.of(doc1));
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList())).thenReturn(Map.of());
        when(documentMapper.toArgumentResponse(eq(doc1), eq(Map.of()))).thenReturn(r1);
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false)))
                .thenReturn(new ArgumentPageResponse(List.of(r1), false, false));

        debateQueryService.arguments(1, 10, null, null, 10);

        verify(reactionService).findReactionCountsByArgumentIds(eq(1), anyList());
        verify(reactionCacheService, never()).getGroupedCounts(anyInt(), anyList());
    }

    @Test
    void arguments_pagination_hasOlderSetWhenMoreThanLimit() {
        var now = Instant.now();
        var docs = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> buildArgDoc("arg-" + i, now.minusSeconds(i)))
                .toList();
        var responses = docs.subList(0, 10).stream()
                .map(d -> buildArgResponse(d.getArgumentId()))
                .toList();

        when(argumentService.findRecentArguments(1, 11)).thenReturn(docs);
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList())).thenReturn(Map.of());
        for (int i = 0; i < 10; i++) {
            when(documentMapper.toArgumentResponse(eq(docs.get(i)), eq(Map.of())))
                    .thenReturn(responses.get(i));
        }
        when(documentMapper.toArgumentPageResponse(anyList(), eq(true), eq(false)))
                .thenReturn(new ArgumentPageResponse(responses, true, false));

        var result = debateQueryService.arguments(1, 10, null, null, 10);

        assertThat(result.hasOlder()).isTrue();
        assertThat(result.hasNewer()).isFalse();
    }

    @Test
    void arguments_pagination_noOlderWhenExactLimit() {
        var now = Instant.now();
        var docs = java.util.stream.IntStream.range(0, 10)
                .mapToObj(i -> buildArgDoc("arg-" + i, now.minusSeconds(i)))
                .toList();
        var responses = docs.stream()
                .map(d -> buildArgResponse(d.getArgumentId()))
                .toList();

        when(argumentService.findRecentArguments(1, 11)).thenReturn(docs);
        when(debateCacheService.isDebateCached(1)).thenReturn(false);
        when(reactionService.findReactionCountsByArgumentIds(eq(1), anyList())).thenReturn(Map.of());
        for (int i = 0; i < 10; i++) {
            when(documentMapper.toArgumentResponse(eq(docs.get(i)), eq(Map.of())))
                    .thenReturn(responses.get(i));
        }
        when(documentMapper.toArgumentPageResponse(anyList(), eq(false), eq(false)))
                .thenReturn(new ArgumentPageResponse(responses, false, false));

        var result = debateQueryService.arguments(1, 10, null, null, 10);

        assertThat(result.hasOlder()).isFalse();
    }

    @Test
    void participants_liveDebate_shouldReadFromRedis() {
        var pageable = PageRequest.of(0, 10);
        var redisPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);

        when(debateCacheService.isParticipantsCached(1)).thenReturn(true);
        when(debateCacheService.getLiveParticipants(1, null, pageable)).thenReturn(redisPage);

        var result = debateQueryService.participants(1, 10, null, pageable);

        assertThat(result).isNotNull();
        verify(debateCacheService).getLiveParticipants(1, null, pageable);
        verify(participantDocumentService, never()).getParticipantsPaginated(anyInt(), anyString(), any());
    }

    @Test
    void participants_completedDebate_shouldReadFromMongo() {
        var pageable = PageRequest.of(0, 10);
        var mongoPage = new PageImpl<ParticipantResponse>(List.of(), pageable, 0);

        when(debateCacheService.isParticipantsCached(1)).thenReturn(false);
        when(participantDocumentService.getParticipantsPaginated(1, null, pageable)).thenReturn(mongoPage);

        var result = debateQueryService.participants(1, 10, null, pageable);

        assertThat(result).isNotNull();
        verify(participantDocumentService).getParticipantsPaginated(1, null, pageable);
        verify(debateCacheService, never()).getLiveParticipants(anyInt(), anyString(), any());
    }
}
