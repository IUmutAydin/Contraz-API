package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.DebateOutcome;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ResultType;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.repository.debate.DebateOutcomeRepository;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import com.founder.debateapp.service.query.DebateQueryService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.cache.CachedLiveDebate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateQueryServiceTest {

    @Mock
    private SessionService sessionService;

    @Mock
    private ParticipantDocumentService participantDocumentService;

    @Mock
    private VoteService voteService;

    @Mock
    private DebateCacheService debateCacheService;

    @Mock
    private DebateOutcomeRepository outcomeRepository;

    @Mock
    private DocumentMapper documentMapper;

    @InjectMocks
    private DebateQueryService debateQueryService;

    @Test
    void votes_liveDebateCacheHit_shouldReturnCachedVotes() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(sessionService.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
        var cached = new VoteCountResponse(15, 10, 25);
        when(debateCacheService.getCachedVoteCounts(1)).thenReturn(cached);

        var result = debateQueryService.votes(1, 10);

        assertThat(result).isEqualTo(cached);
        verify(voteService, never()).getVoteCounts(anyInt());
    }

    @Test
    void votes_liveDebateCacheMiss_shouldCallVoteService() {
        var session = DebateSessionDocument.builder().debateId(1).status("LIVE").build();
        when(sessionService.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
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
        when(sessionService.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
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
                .topic("Topic")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags("science,tech")
                .creatorId(10)
                .creatorFirstName("John")
                .creatorLastName("Doe")
                .creatorUserName("johndoe")
                .scheduledAt("2025-01-01T00:00:00Z")
                .startedAt("2025-01-01T01:00:00Z")
                .durationMinutes(60)
                .createdAt("2025-01-01T00:00:00Z")
                .build();
        when(debateCacheService.getAllCachedLiveDebates()).thenReturn(List.of(cached));
        when(debateCacheService.isParticipantsCached(1)).thenReturn(true);
        when(debateCacheService.getCachedParticipantCount(1)).thenReturn(42);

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
                .topic("Topic")
                .status("LIVE")
                .format("TEAM")
                .visibility("PUBLIC")
                .creatorId(20)
                .creatorFirstName("Jane")
                .creatorLastName("Smith")
                .creatorUserName("janesmith")
                .build();
        when(debateCacheService.getAllCachedLiveDebates()).thenReturn(List.of(cached));
        when(debateCacheService.isParticipantsCached(2)).thenReturn(false);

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
        when(sessionService.findByDebateIdWithReadAccess(1, 10)).thenReturn(session);
        when(participantDocumentService.countAcceptedParticipants(1)).thenReturn(30L);

        var response = DebateDetailResponse.builder()
                .debateId(1)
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

        var result = debateQueryService.detail(1, 10);

        assertThat(result).isNotNull();
        assertThat(result.debateId()).isEqualTo(1);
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
        when(sessionService.findByDebateIdWithReadAccess(2, 10)).thenReturn(session);
        when(debateCacheService.isParticipantsCached(2)).thenReturn(false);
        when(participantDocumentService.countAcceptedParticipants(2)).thenReturn(5L);

        var response = DebateDetailResponse.builder()
                .debateId(2)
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
        when(sessionService.findByDebateIdWithReadAccess(3, 10)).thenReturn(session);
        when(debateCacheService.isParticipantsCached(3)).thenReturn(true);
        when(debateCacheService.getCachedParticipantCount(3)).thenReturn(15);

        var response = DebateDetailResponse.builder()
                .debateId(3)
                .status("LIVE")
                .build();
        when(documentMapper.toDetailResponse(session, 15)).thenReturn(response);
        when(outcomeRepository.findByDebateId(3)).thenReturn(Optional.empty());

        var result = debateQueryService.detail(3, 10);

        assertThat(result).isNotNull();
        assertThat(result.debateId()).isEqualTo(3);
        verify(participantDocumentService, never()).countAcceptedParticipants(anyInt());
    }

    @Test
    void votes_scheduledDebate_shouldCallVoteServiceDirectly() {
        var session = DebateSessionDocument.builder().debateId(5).status("SCHEDULED").build();
        when(sessionService.findByDebateIdWithReadAccess(5, 10)).thenReturn(session);
        var votes = new VoteCountResponse(0, 0, 0);
        when(voteService.getVoteCounts(5)).thenReturn(votes);

        var result = debateQueryService.votes(5, 10);

        assertThat(result).isEqualTo(votes);
        verify(debateCacheService, never()).getCachedVoteCounts(anyInt());
    }
}
