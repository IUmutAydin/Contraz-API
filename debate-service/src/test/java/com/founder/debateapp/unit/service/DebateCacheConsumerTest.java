package com.founder.debateapp.unit.service;

import com.founder.debateapp.event.*;
import com.founder.debateapp.kafka.consumer.DebateCacheConsumer;
import com.founder.debateapp.service.redis.DebateLiveCacheService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateCacheConsumerTest {

    @Mock private DebateLiveCacheService liveCacheService;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateVoteCacheService voteCacheService;

    @InjectMocks private DebateCacheConsumer consumer;

    @Test
    void handleDebateStarted_shouldUpsertLiveDebate() {
        var event = new DebateStartedEvent(1, "LIVE", Instant.now());

        consumer.handleDebateStarted(event);

        verify(liveCacheService).upsertLiveDebate(1);
    }

    @Test
    void handleDebateUpdated_shouldRefreshLiveDebate() {
        var event = new DebateUpdatedEvent(1, "Title", "desc", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, null, false);

        consumer.handleDebateUpdated(event);

        verify(liveCacheService).refreshLiveDebate(1);
    }

    @Test
    void handleDebateCompleted_shouldInvalidateDebate() {
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now());

        consumer.handleDebateCompleted(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateCancelled_shouldInvalidateDebate() {
        var event = new DebateCancelledEvent(1, "CANCELLED");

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

        consumer.handleVoteCast(event);

        verify(voteCacheService).incrementVote(10, "FOR");
        verify(voteCacheService, never()).decrementVote(anyInt(), anyString());
    }

    @Test
    void handleVoteCast_changedVote_shouldDecrementOldAndIncrementNew() {
        var event = new VoteCastEvent(1, 10, 20, "AGAINST", "FOR");

        consumer.handleVoteCast(event);

        verify(voteCacheService).decrementVote(10, "FOR");
        verify(voteCacheService).incrementVote(10, "AGAINST");
    }

    @Test
    void handleParticipantJoined_shouldCacheParticipantAndAddToSet() {
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        consumer.handleParticipantJoined(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(10, 20);
    }

    @Test
    void handleParticipantLeft_shouldRemoveParticipant() {
        var event = new ParticipantLeftEvent(5, 10, 20, "LEFT");

        consumer.handleParticipantLeft(event);

        verify(participantCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantKicked_shouldRemoveParticipant() {
        var event = new ParticipantKickedEvent(6, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "KICKED");

        consumer.handleParticipantKicked(event);

        verify(participantCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSide() {
        var event = new ParticipantSideChangedEvent(10, 10, 20, "FOR");

        consumer.handleParticipantSideChanged(event);

        verify(participantCacheService).updateParticipantSide(10, 20, "FOR");
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRole() {
        var event = new ParticipantModeratorAssignedEvent(8, 10, 20, "John", "Doe", "johndoe", "MODERATOR");

        consumer.handleParticipantModeratorAssigned(event);

        verify(participantCacheService).updateParticipantRole(10, 20, "MODERATOR");
    }

    @Test
    void handleParticipantModeratorRemoved_shouldUpdateRole() {
        var event = new ParticipantModeratorRemovedEvent(9, 10, 20, "John", "Doe", "johndoe", "PARTICIPANT");

        consumer.handleParticipantModeratorRemoved(event);

        verify(participantCacheService).updateParticipantRole(10, 20, "PARTICIPANT");
    }

    @Test
    void handleParticipantAccepted_shouldCacheAndAddToSet() {
        var event = new ParticipantAcceptedEvent(3, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        consumer.handleParticipantAccepted(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(10, 20);
    }

    @Test
    void handleParticipantJoinRequested_shouldCacheWithoutSetAdd() {
        var event = new ParticipantJoinRequestedEvent(7, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");

        consumer.handleParticipantJoinRequested(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        verify(participantCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantInvited_shouldCacheParticipant() {
        var event = new ParticipantInvitedEvent(1, 1, 2, "Test", "User", "testuser", "OBSERVER", "PARTICIPANT", "INVITED");

        consumer.handleParticipantInvited(event);

        verify(participantCacheService).cacheParticipant(1, 2, "OBSERVER", "PARTICIPANT", "INVITED");
        verify(participantCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantDeclined_shouldCacheWithNullSideAndRole() {
        var event = new ParticipantDeclinedEvent(1, 1, 2, "DECLINED");

        consumer.handleParticipantDeclined(event);

        verify(participantCacheService).cacheParticipant(1, 2, null, null, "DECLINED");
    }
}
