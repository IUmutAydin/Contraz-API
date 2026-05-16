package com.founder.debateapp.unit.service.sync;

import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.event.*;
import com.founder.debateapp.service.redis.DebateLiveCacheService;
import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.DebateVoteCacheService;
import com.founder.debateapp.service.sync.SyncErrorHandler;
import com.founder.debateapp.service.sync.debate.DebateCacheListener;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DebateCacheListenerTest {

    @Mock private DebateLiveCacheService liveCacheService;
    @Mock private DebateParticipantCacheService participantCacheService;
    @Mock private DebateVoteCacheService voteCacheService;
    @Mock private OutboxHelper outboxHelper;
    @Mock private SyncErrorHandler syncErrorHandler;

    @InjectMocks private DebateCacheListener listener;

    private void setupSyncErrorHandler() {
        doAnswer(inv -> {
            Runnable action = inv.getArgument(1, Runnable.class);
            action.run();
            return null;
        }).when(syncErrorHandler).handle(anyString(), any(Runnable.class));
    }

    @Test
    void handleDebateStarted_shouldUpsertLiveDebate() {
        setupSyncErrorHandler();
        var event = new DebateStartedEvent(1, "LIVE", java.time.Instant.now());

        listener.handleDebateStarted(event);

        verify(liveCacheService).upsertLiveDebate(1);
    }

    @Test
    void handleDebateUpdated_shouldRefreshLiveDebate() {
        setupSyncErrorHandler();
        var event = new DebateUpdatedEvent(1, "Title", "desc", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, null, false);

        listener.handleDebateUpdated(event);

        verify(liveCacheService).refreshLiveDebate(1);
    }

    @Test
    void handleDebateCompleted_shouldInvalidateDebate() {
        setupSyncErrorHandler();
        var event = new DebateCompletedEvent(1, "COMPLETED", java.time.Instant.now());

        listener.handleDebateCompleted(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateCancelled_shouldInvalidateDebate() {
        setupSyncErrorHandler();
        var event = new DebateCancelledEvent(1, "CANCELLED");

        listener.handleDebateCancelled(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateDeleted_shouldInvalidateDebate() {
        setupSyncErrorHandler();
        var event = new DebateDeletedEvent(1);

        listener.handleDebateDeleted(event);

        verify(liveCacheService).invalidateDebate(1);
    }

    @Test
    void handleVoteCast_newVote_shouldIncrementVote() {
        setupSyncErrorHandler();
        var event = new VoteCastEvent(1, 10, 20, "FOR", null);

        listener.handleVoteCast(event);

        verify(voteCacheService).incrementVote(10, "FOR");
        verify(voteCacheService, never()).decrementVote(anyInt(), anyString());
        verify(outboxHelper).markProcessed("1", AggregateType.VOTE);
    }

    @Test
    void handleVoteCast_changedVote_shouldDecrementOldAndIncrementNew() {
        setupSyncErrorHandler();
        var event = new VoteCastEvent(1, 10, 20, "AGAINST", "FOR");

        listener.handleVoteCast(event);

        verify(voteCacheService).decrementVote(10, "FOR");
        verify(voteCacheService).incrementVote(10, "AGAINST");
        verify(outboxHelper).markProcessed("1", AggregateType.VOTE);
    }

    @Test
    void handleParticipantJoined_shouldCacheParticipantAndAddToSet() {
        setupSyncErrorHandler();
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        listener.handleParticipantJoined(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(10, 20);
    }

    @Test
    void handleParticipantLeft_shouldRemoveParticipant() {
        setupSyncErrorHandler();
        var event = new ParticipantLeftEvent(5, 10, 20, "LEFT");

        listener.handleParticipantLeft(event);

        verify(participantCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantKicked_shouldRemoveParticipant() {
        setupSyncErrorHandler();
        var event = new ParticipantKickedEvent(6, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "KICKED");

        listener.handleParticipantKicked(event);

        verify(participantCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSide() {
        setupSyncErrorHandler();
        var event = new ParticipantSideChangedEvent(10, 10, 20, "FOR");

        listener.handleParticipantSideChanged(event);

        verify(participantCacheService).updateParticipantSide(10, 20, "FOR");
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRole() {
        setupSyncErrorHandler();
        var event = new ParticipantModeratorAssignedEvent(8, 10, 20, "John", "Doe", "johndoe", "MODERATOR");

        listener.handleParticipantModeratorAssigned(event);

        verify(participantCacheService).updateParticipantRole(10, 20, "MODERATOR");
    }

    @Test
    void handleParticipantModeratorRemoved_shouldUpdateRole() {
        setupSyncErrorHandler();
        var event = new ParticipantModeratorRemovedEvent(9, 10, 20, "John", "Doe", "johndoe", "PARTICIPANT");

        listener.handleParticipantModeratorRemoved(event);

        verify(participantCacheService).updateParticipantRole(10, 20, "PARTICIPANT");
    }

    @Test
    void handleParticipantAccepted_shouldCacheAndAddToSet() {
        setupSyncErrorHandler();
        var event = new ParticipantAcceptedEvent(3, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        listener.handleParticipantAccepted(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(participantCacheService).addParticipantToSet(10, 20);
    }

    @Test
    void handleParticipantJoinRequested_shouldCacheWithoutSetAdd() {
        setupSyncErrorHandler();
        var event = new ParticipantJoinRequestedEvent(7, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");

        listener.handleParticipantJoinRequested(event);

        verify(participantCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        verify(participantCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantInvited_shouldCacheParticipant() {
        setupSyncErrorHandler();
        var event = new ParticipantInvitedEvent(1, 1, 2, "Test", "User", "testuser", "OBSERVER", "PARTICIPANT", "INVITED");

        listener.handleParticipantInvited(event);

        verify(participantCacheService).cacheParticipant(1, 2, "OBSERVER", "PARTICIPANT", "INVITED");
        verify(participantCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantDeclined_shouldCacheWithNullSideAndRole() {
        setupSyncErrorHandler();
        var event = new ParticipantDeclinedEvent(1, 1, 2, "DECLINED");

        listener.handleParticipantDeclined(event);

        verify(participantCacheService).cacheParticipant(1, 2, null, null, "DECLINED");
    }
}
