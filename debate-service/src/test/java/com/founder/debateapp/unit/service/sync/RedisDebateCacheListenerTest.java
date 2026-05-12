package com.founder.debateapp.unit.service.sync;

import com.founder.debateapp.event.sync.*;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.listener.redis.RedisDebateCacheListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisDebateCacheListenerTest {

    @Mock private DebateCacheService debateCacheService;
    @Mock private UserProfileCacheService userProfileCacheService;
    @Mock private SyncErrorHandler syncErrorHandler;

    @InjectMocks private RedisDebateCacheListener listener;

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

        verify(debateCacheService).upsertLiveDebate(1);
    }

    @Test
    void handleDebateUpdated_shouldRefreshLiveDebate() {
        setupSyncErrorHandler();
        var event = new DebateUpdatedEvent(1, "Title", "desc", "DRAFT", "ONE_VS_ONE", "PUBLIC",
                "en", 2, null, 60, null, null, false);

        listener.handleDebateUpdated(event);

        verify(debateCacheService).refreshLiveDebate(1);
    }

    @Test
    void handleDebateCompleted_shouldInvalidateDebate() {
        setupSyncErrorHandler();
        var event = new DebateCompletedEvent(1, "COMPLETED", java.time.Instant.now());

        listener.handleDebateCompleted(event);

        verify(debateCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateCancelled_shouldInvalidateDebate() {
        setupSyncErrorHandler();
        var event = new DebateCancelledEvent(1, "CANCELLED");

        listener.handleDebateCancelled(event);

        verify(debateCacheService).invalidateDebate(1);
    }

    @Test
    void handleDebateDeleted_shouldInvalidateDebate() {
        setupSyncErrorHandler();
        var event = new DebateDeletedEvent(1);

        listener.handleDebateDeleted(event);

        verify(debateCacheService).invalidateDebate(1);
    }

    @Test
    void handleVoteCast_newVote_shouldIncrementVote() {
        setupSyncErrorHandler();
        var event = new VoteCastEvent(1, 10, 20, "FOR", null);

        listener.handleVoteCast(event);

        verify(debateCacheService).incrementVote(10, "FOR");
        verify(debateCacheService, never()).decrementVote(anyInt(), anyString());
    }

    @Test
    void handleVoteCast_changedVote_shouldDecrementOldAndIncrementNew() {
        setupSyncErrorHandler();
        var event = new VoteCastEvent(1, 10, 20, "AGAINST", "FOR");

        listener.handleVoteCast(event);

        verify(debateCacheService).decrementVote(10, "FOR");
        verify(debateCacheService).incrementVote(10, "AGAINST");
    }

    @Test
    void handleParticipantJoined_shouldCacheParticipantAndAddToSet() {
        setupSyncErrorHandler();
        var event = new ParticipantJoinedEvent(1, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        listener.handleParticipantJoined(event);

        verify(debateCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(debateCacheService).addParticipantToSet(10, 20);
        verify(userProfileCacheService).upsertProfile(any(CachedUserProfile.class));
    }

    @Test
    void handleParticipantLeft_shouldRemoveParticipant() {
        setupSyncErrorHandler();
        var event = new ParticipantLeftEvent(5, 10, 20, "LEFT");

        listener.handleParticipantLeft(event);

        verify(debateCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantKicked_shouldRemoveParticipant() {
        setupSyncErrorHandler();
        var event = new ParticipantKickedEvent(6, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "KICKED");

        listener.handleParticipantKicked(event);

        verify(debateCacheService).removeParticipant(10, 20);
    }

    @Test
    void handleParticipantSideChanged_shouldUpdateSide() {
        setupSyncErrorHandler();
        var event = new ParticipantSideChangedEvent(10, 10, 20, "FOR");

        listener.handleParticipantSideChanged(event);

        verify(debateCacheService).updateParticipantSide(10, 20, "FOR");
    }

    @Test
    void handleParticipantModeratorAssigned_shouldUpdateRole() {
        setupSyncErrorHandler();
        var event = new ParticipantModeratorAssignedEvent(8, 10, 20, "John", "Doe", "johndoe", "MODERATOR");

        listener.handleParticipantModeratorAssigned(event);

        verify(debateCacheService).updateParticipantRole(10, 20, "MODERATOR");
    }

    @Test
    void handleParticipantModeratorRemoved_shouldUpdateRole() {
        setupSyncErrorHandler();
        var event = new ParticipantModeratorRemovedEvent(9, 10, 20, "John", "Doe", "johndoe", "PARTICIPANT");

        listener.handleParticipantModeratorRemoved(event);

        verify(debateCacheService).updateParticipantRole(10, 20, "PARTICIPANT");
    }

    @Test
    void handleParticipantAccepted_shouldCacheAndAddToSet() {
        setupSyncErrorHandler();
        var event = new ParticipantAcceptedEvent(3, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "ACCEPTED");

        listener.handleParticipantAccepted(event);

        verify(debateCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "ACCEPTED");
        verify(debateCacheService).addParticipantToSet(10, 20);
        verify(userProfileCacheService).upsertProfile(any(CachedUserProfile.class));
    }

    @Test
    void handleParticipantJoinRequested_shouldCacheWithoutSetAdd() {
        setupSyncErrorHandler();
        var event = new ParticipantJoinRequestedEvent(7, 10, 20, "John", "Doe", "johndoe", "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");

        listener.handleParticipantJoinRequested(event);

        verify(debateCacheService).cacheParticipant(10, 20, "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED");
        verify(debateCacheService, never()).addParticipantToSet(anyInt(), anyInt());
        verify(userProfileCacheService).upsertProfile(any(CachedUserProfile.class));
    }

    @Test
    void handleParticipantInvited_shouldCacheParticipantAndUpsertProfile() {
        setupSyncErrorHandler();
        var event = new ParticipantInvitedEvent(1, 1, 2, "Test", "User", "testuser", "OBSERVER", "PARTICIPANT", "INVITED");

        listener.handleParticipantInvited(event);

        verify(debateCacheService).cacheParticipant(1, 2, "OBSERVER", "PARTICIPANT", "INVITED");
        verify(userProfileCacheService).upsertProfile(any(CachedUserProfile.class));
        verify(debateCacheService, never()).addParticipantToSet(anyInt(), anyInt());
    }

    @Test
    void handleParticipantDeclined_shouldCacheWithNullSideAndRole() {
        setupSyncErrorHandler();
        var event = new ParticipantDeclinedEvent(1, 1, 2, "DECLINED");

        listener.handleParticipantDeclined(event);

        verify(debateCacheService).cacheParticipant(1, 2, null, null, "DECLINED");
        verify(userProfileCacheService, never()).upsertProfile(any(CachedUserProfile.class));
    }
}
