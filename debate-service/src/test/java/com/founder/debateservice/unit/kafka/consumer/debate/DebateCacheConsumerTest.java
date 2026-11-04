package com.founder.debateservice.unit.kafka.consumer.debate;

import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.vote.VoteCastEvent;
import com.founder.debateservice.event.vote.VoteClosedEvent;
import com.founder.debateservice.event.vote.VoteOpenedEvent;
import com.founder.debateservice.event.vote.MvpVoteCastEvent;
import com.founder.debateservice.kafka.consumer.debate.DebateCacheConsumer;
import com.founder.debateservice.mapper.cache.CacheMapper;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.DebateMvpVoteCacheService;
import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.DebateVoteCacheService;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateCacheConsumerTest {

    @Mock private CacheMapper cacheMapper;
    @Mock private DebateLiveCacheService liveCacheService;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateVoteCacheService voteCacheService;
    @Mock private DebateMvpVoteCacheService mvpVoteCacheService;
    @Mock private WsPublisher wsPublisher;

    @InjectMocks private DebateCacheConsumer consumer;

    @Test
    void handleDebateStarted_shouldCacheLiveDebateAndCreatorParticipant() {
        var now = Instant.now();
        var event = new DebateStartedEvent(1, "Test", "ONE_VS_ONE", "PUBLIC", List.of(), 100, now,
                "LIVE", now, List.of(), null, null, null, 200, 20);
        var doc = LiveDebateDocument.builder().id(1).maxParticipants(200).maxDebaters(20).build();
        when(cacheMapper.toLiveDebateDocument(event)).thenReturn(doc);

        consumer.handleDebateStarted(event);

        verify(liveCacheService).cacheLiveDebate(doc);
        assertThat(doc.getMaxParticipants()).isEqualTo(200);
        assertThat(doc.getMaxDebaters()).isEqualTo(20);
        verify(participantCacheService).cacheParticipant(1, 100, "OBSERVER", "CREATOR", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(1, 100);
    }

    @Test
    void handleDebateUpdated_liveStatus_shouldUpdateLiveDebate() {
        var now = Instant.now();
        var event = new DebateUpdatedEvent(1, "Title", "desc", 100, now, "LIVE", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, null, false);

        consumer.handleDebateUpdated(event);

        verify(liveCacheService).updateLiveDebate(event);
    }

    @Test
    void handleDebateUpdated_nonLiveStatus_shouldNotCache() {
        var event = new DebateUpdatedEvent(1, "Title", "desc", 100, null, "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, null, false);

        consumer.handleDebateUpdated(event);

        verify(liveCacheService, never()).updateLiveDebate(any());
        verify(liveCacheService, never()).cacheLiveDebate(any());
    }

    @Test
    void handleDebateCompleted_shouldInvalidateDebate() {
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(100));

        consumer.handleDebateCompleted(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateCancelled_shouldInvalidateDebate() {
        var event = new DebateCancelledEvent(1, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(100));

        consumer.handleDebateCancelled(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateDeleted_shouldInvalidateDebate() {
        var event = new DebateDeletedEvent(1);

        consumer.handleDebateDeleted(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleVoteCast_newVote_shouldIncrementVote() {
        var event = new VoteCastEvent(1, 10, 20, "FOR", null);
        when(voteCacheService.getCachedVoteCounts(10)).thenReturn(VoteCountResponse.builder()
                .forVotes(1).againstVotes(0).totalVotes(1).voteStatus("OPEN").build());

        consumer.handleVoteCast(event);

        verify(voteCacheService).incrementVote(10, "FOR");
        verify(voteCacheService, never()).decrementVote(anyInt(), anyString());
        verify(wsPublisher).publishToDebate(eq(10), eq("VOTE_CAST"), any(VoteCountResponse.class));
    }

    @Test
    void handleVoteCast_changedVote_shouldDecrementOldAndIncrementNew() {
        var event = new VoteCastEvent(1, 10, 20, "AGAINST", "FOR");
        when(voteCacheService.getCachedVoteCounts(10)).thenReturn(VoteCountResponse.builder()
                .forVotes(0).againstVotes(1).totalVotes(1).voteStatus("OPEN").build());

        consumer.handleVoteCast(event);

        verify(voteCacheService).decrementVote(10, "FOR");
        verify(voteCacheService).incrementVote(10, "AGAINST");
        verify(wsPublisher).publishToDebate(eq(10), eq("VOTE_CAST"), any(VoteCountResponse.class));
    }

    @Test
    void handleMvpVoteCast_newVote_shouldIncrementCandidateAndPublishSnapshot() {
        var event = new MvpVoteCastEvent(1, 10, 20, 30, null);
        var snapshot = List.of(MvpVoteResult.builder().userId(30).voteCount(1).build());
        when(mvpVoteCacheService.getCachedMvpVotes(10)).thenReturn(snapshot);

        consumer.handleMvpVoteCast(event);

        verify(mvpVoteCacheService).incrementVote(10, 30);
        verify(wsPublisher).publishToDebate(10, "MVP_VOTE_CAST", snapshot);
    }

    @Test
    void handleMvpVoteCast_changedVote_shouldMoveCandidateCount() {
        var event = new MvpVoteCastEvent(1, 10, 20, 30, 25);
        when(mvpVoteCacheService.getCachedMvpVotes(10)).thenReturn(List.of());

        consumer.handleMvpVoteCast(event);

        verify(mvpVoteCacheService).decrementVote(10, 25);
        verify(mvpVoteCacheService).incrementVote(10, 30);
    }

    @Test
    void handleParticipantJoined_shouldCacheParticipantAndAddToSet() {
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe", "picture-20", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        consumer.handleParticipantJoined(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(10, 20);
    }

    @Test
    void handleParticipantLeft_shouldRemoveParticipant() {
        var event = new ParticipantLeftEvent(5, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT");

        consumer.handleParticipantLeft(event);

        verify(participantCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantKicked_shouldRemoveParticipant() {
        var event = new ParticipantKickedEvent(6, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "KICKED", "Test Debate");

        consumer.handleParticipantKicked(event);

        verify(participantCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSideViaCacheParticipant() {
        var event = new ParticipantSideChangedEvent(10, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "FOR", "PARTICIPANT", "ACCEPTED", "Test Debate");

        consumer.handleParticipantSideChanged(event);

        verify(participantCacheService).cacheParticipant(10, 20, "FOR", "PARTICIPANT", "ACCEPTED");
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRoleViaCacheParticipant() {
        var event = new ParticipantModeratorAssignedEvent(8, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "FOR", "MODERATOR", "ACCEPTED", "Test Debate");

        consumer.handleParticipantModeratorAssigned(event);

        verify(participantCacheService).cacheParticipant(10, 20, "FOR", "MODERATOR", "ACCEPTED");
    }

    @Test
    void handleParticipantModeratorRemoved_shouldUpdateRoleViaCacheParticipant() {
        var event = new ParticipantModeratorRemovedEvent(9, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "FOR", "PARTICIPANT", "ACCEPTED", "Test Debate");

        consumer.handleParticipantModeratorRemoved(event);

        verify(participantCacheService).cacheParticipant(10, 20, "FOR", "PARTICIPANT", "ACCEPTED");
    }

    @Test
    void handleParticipantAccepted_shouldCacheAndAddToSet() {
        var event = new ParticipantAcceptedEvent(3, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "ACCEPTED", "Test Debate");

        consumer.handleParticipantAccepted(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(10, 20);
    }

    @Test
    void handleParticipantJoinRequested_shouldCacheWithoutSetAdd() {
        var event = new ParticipantJoinRequestedEvent(7, 10, 20, "John", "Doe", "johndoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED", List.of(10), "Test Debate");

        consumer.handleParticipantJoinRequested(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        verify(participantCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantInvited_shouldCacheParticipant() {
        var event = new ParticipantInvitedEvent(1, 1, 2, "Test", "User", "testuser", "picture-2",
                "OBSERVER", "PARTICIPANT", "INVITED", "Test Debate");

        consumer.handleParticipantInvited(event);

        verify(participantCacheService).cacheParticipant(1, 2, "OBSERVER", "PARTICIPANT", "INVITED");
        verify(participantCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantDeclined_shouldCacheFullState() {
        var event = new ParticipantDeclinedEvent(1, 1, 2, "OBSERVER", "PARTICIPANT", "DECLINED",
                "Test", "User", "testuser", "picture-2", List.of(10), "Test Debate");

        consumer.handleParticipantDeclined(event);

        verify(participantCacheService).cacheParticipant(1, 2, "OBSERVER", "PARTICIPANT", "DECLINED");
    }

    @Test
    void handleVoteOpened_shouldCacheVoteStatus() {
        var event = new VoteOpenedEvent(1, "OPEN", null);

        consumer.handleVoteOpened(event);

        verify(voteCacheService).cacheVoteStatus(1, "OPEN", null);
    }

    @Test
    void handleVoteClosed_shouldCacheVoteStatus() {
        var event = new VoteClosedEvent(1, "COMPLETED");
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(5).againstVotes(3).totalVotes(8).voteStatus("COMPLETED").build());

        consumer.handleVoteClosed(event);

        verify(voteCacheService).cacheVoteStatus(1, "COMPLETED", null);
        verify(wsPublisher).publishToDebate(eq(1), eq("VOTE_CLOSED"), any(VoteCountResponse.class));
    }

    @Test
    void handleVoteClosed_shouldPublishMvpSnapshot() {
        var event = new VoteClosedEvent(1, "COMPLETED");
        var mvpSnapshot = List.of(MvpVoteResult.builder().userId(20).voteCount(4).build());
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(VoteCountResponse.builder()
                .forVotes(5).againstVotes(3).totalVotes(8).build());
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(mvpSnapshot);

        consumer.handleVoteClosed(event);

        verify(wsPublisher).publishToDebate(1, "VOTE_CLOSED", VoteCountResponse.builder()
                .forVotes(5).againstVotes(3).totalVotes(8).build());
        verify(wsPublisher).publishToDebate(1, "MVP_VOTE_CLOSED", mvpSnapshot);
    }

    @Test
    void handleVoteCast_nullSnapshot_shouldNotPublish() {
        var event = new VoteCastEvent(1, 10, 20, "FOR", null);
        when(voteCacheService.getCachedVoteCounts(10)).thenReturn(null);

        consumer.handleVoteCast(event);

        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void handleDebateDepleted_shouldInvalidateDebate() {
        var event = new DebateDepletedEvent(1, "DEPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(100));

        consumer.handleDebateDepleted(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleVoteClosed_nullSnapshot_shouldNotPublish() {
        var event = new VoteClosedEvent(1, "COMPLETED");
        when(voteCacheService.getCachedVoteCounts(1)).thenReturn(null);
        when(mvpVoteCacheService.getCachedMvpVotes(1)).thenReturn(null);

        consumer.handleVoteClosed(event);

        verify(voteCacheService).cacheVoteStatus(1, "COMPLETED", null);
        verify(wsPublisher, never()).publishToDebate(anyInt(), anyString(), any());
    }

    @Test
    void handleVoteOpened_cachesVoteEndsAt() {
        var endsAt = Instant.parse("2026-07-01T12:00:00Z");
        var event = new VoteOpenedEvent(1, "OPEN", endsAt);

        consumer.handleVoteOpened(event);

        verify(voteCacheService).cacheVoteStatus(1, "OPEN", endsAt);
    }

    @Test
    void handleVoteClosed_passesNullVoteEndsAt() {
        var event = new VoteClosedEvent(1, "COMPLETED");

        consumer.handleVoteClosed(event);

        verify(voteCacheService).cacheVoteStatus(1, "COMPLETED", null);
    }
}
