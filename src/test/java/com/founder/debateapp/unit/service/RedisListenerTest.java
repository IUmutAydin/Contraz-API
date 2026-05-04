package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.service.document.debate.SessionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.listener.redis.RedisDebateCacheListener;
import com.founder.debateapp.service.sync.listener.redis.RedisProfileCacheListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RedisListenerTest {

    @Nested
    class RedisDebateCacheListenerTest {

        @Mock
        private DebateCacheService debateCacheService;

        @Mock
        private UserProfileCacheService userProfileCacheService;

        @Mock
        private SessionService sessionService;

        @Mock
        private SyncErrorHandler errorHandler;

        @InjectMocks
        private RedisDebateCacheListener listener;

        @BeforeEach
        void setUp() {
            lenient().doAnswer(inv -> {
                ((Runnable) inv.getArgument(1)).run();
                return null;
            }).when(errorHandler).handle(anyString(), any(Runnable.class));
        }

        @Test
        void handleDebateStarted_shouldFindSessionAndCacheLiveDebate() {
            // Given
            var doc = DebateSessionDocument.builder().debateId(1).title("Test").build();
            when(sessionService.findByDebateId(1)).thenReturn(Optional.of(doc));

            var event = new DebateStartedEvent(1, "LIVE", Instant.now());

            // When
            listener.handleDebateStarted(event);

            // Then
            verify(sessionService).findByDebateId(1);
            verify(debateCacheService).cacheLiveDebate(doc);
        }

        @Test
        void handleDebateStarted_sessionNotFound_shouldNotCache() {
            // Given
            when(sessionService.findByDebateId(1)).thenReturn(Optional.empty());
            var event = new DebateStartedEvent(1, "LIVE", Instant.now());

            // When
            listener.handleDebateStarted(event);

            // Then
            verify(debateCacheService, never()).cacheLiveDebate(any());
        }

        @Test
        void handleDebateUpdated_debateCached_shouldRefreshCache() {
            // Given
            when(debateCacheService.isDebateCached(1)).thenReturn(true);
            var doc = DebateSessionDocument.builder().debateId(1).title("Updated").build();
            when(sessionService.findByDebateId(1)).thenReturn(Optional.of(doc));

            var event = new DebateUpdatedEvent(1, "Updated", null, null, null,
                    null, null, null, null, null, null, null, null,
                    null, null, null, false);

            // When
            listener.handleDebateUpdated(event);

            // Then
            verify(debateCacheService).isDebateCached(1);
            verify(sessionService).findByDebateId(1);
            verify(debateCacheService).cacheLiveDebate(doc);
        }

        @Test
        void handleDebateUpdated_debateNotCached_shouldNotRefresh() {
            // Given
            when(debateCacheService.isDebateCached(1)).thenReturn(false);
            var event = new DebateUpdatedEvent(1, "Updated", null, null, null,
                    null, null, null, null, null, null, null, null,
                    null, null, null, false);

            // When
            listener.handleDebateUpdated(event);

            // Then
            verify(debateCacheService).isDebateCached(1);
            verify(sessionService, never()).findByDebateId(any());
            verify(debateCacheService, never()).cacheLiveDebate(any());
        }

        @Test
        void handleDebateCompleted_shouldInvalidateCache() {
            // Given
            var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now());

            // When
            listener.handleDebateCompleted(event);

            // Then
            verify(debateCacheService).invalidateDebate(1);
        }

        @Test
        void handleDebateCancelled_shouldInvalidateCache() {
            // Given
            var event = new DebateCancelledEvent(1, "CANCELLED");

            // When
            listener.handleDebateCancelled(event);

            // Then
            verify(debateCacheService).invalidateDebate(1);
        }

        @Test
        void handleDebateDeleted_shouldInvalidateCache() {
            // Given
            var event = new DebateDeletedEvent(1);

            // When
            listener.handleDebateDeleted(event);

            // Then
            verify(debateCacheService).invalidateDebate(1);
        }

        @Test
        void handleVoteCast_withPreviousSide_shouldDecrementThenIncrement() {
            // Given
            var event = new VoteCastEvent(10, 1, 100, "AGAINST", "FOR");

            // When
            listener.handleVoteCast(event);

            // Then
            verify(debateCacheService).decrementVote(1, "FOR");
            verify(debateCacheService).incrementVote(1, "AGAINST");
        }

        @Test
        void handleVoteCast_withoutPreviousSide_shouldOnlyIncrement() {
            // Given
            var event = new VoteCastEvent(10, 1, 100, "FOR", null);

            // When
            listener.handleVoteCast(event);

            // Then
            verify(debateCacheService, never()).decrementVote(any(), any());
            verify(debateCacheService).incrementVote(1, "FOR");
        }

        @Test
        void handleParticipantJoined_shouldCacheParticipantAndProfile() {
            // Given
            var event = new ParticipantJoinedEvent(100, 1, 10,
                    "Ali", "Veli", "aliveli",
                    "FOR", "PARTICIPANT", "ACCEPTED");
            when(userProfileCacheService.isCached(10)).thenReturn(false);

            // When
            listener.handleParticipantJoined(event);

            // Then
            verify(debateCacheService).cacheParticipant(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
            verify(debateCacheService).addParticipantToSet(1, 10);
            verify(userProfileCacheService).isCached(10);
            verify(userProfileCacheService).cacheProfile(any(CachedUserProfile.class));
        }

        @Test
        void handleParticipantJoined_profileAlreadyCached_shouldNotRecache() {
            // Given
            var event = new ParticipantJoinedEvent(100, 1, 10,
                    "Ali", "Veli", "aliveli",
                    "FOR", "PARTICIPANT", "ACCEPTED");
            when(userProfileCacheService.isCached(10)).thenReturn(true);

            // When
            listener.handleParticipantJoined(event);

            // Then
            verify(debateCacheService).cacheParticipant(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
            verify(debateCacheService).addParticipantToSet(1, 10);
            verify(userProfileCacheService).isCached(10);
            verify(userProfileCacheService, never()).cacheProfile(any());
        }

        @Test
        void handleParticipantLeft_shouldRemoveFromCache() {
            // Given
            var event = new ParticipantLeftEvent(100, 1, 10, "LEFT");

            // When
            listener.handleParticipantLeft(event);

            // Then
            verify(debateCacheService).updateParticipantStatus(1, 10, "LEFT");
            verify(debateCacheService).removeParticipantFromSet(1, 10);
        }

        @Test
        void handleParticipantKicked_shouldUpdateStatusAndRemoveFromSet() {
            // Given
            var event = new ParticipantKickedEvent(100, 1, 10,
                    "Ali", "Veli", "aliveli",
                    "FOR", "PARTICIPANT", "KICKED");

            // When
            listener.handleParticipantKicked(event);

            // Then
            verify(debateCacheService).updateParticipantStatus(1, 10, "KICKED");
            verify(debateCacheService).removeParticipantFromSet(1, 10);
        }

        @Test
        void handleParticipantJoinRequested_shouldCacheParticipantWithoutSetAdd() {
            // Given
            var event = new ParticipantJoinRequestedEvent(101, 1, 10,
                    "Ali", "Veli", "aliveli",
                    "FOR", "PARTICIPANT", "JOIN_REQUESTED");
            when(userProfileCacheService.isCached(10)).thenReturn(true);

            // When
            listener.handleParticipantJoinRequested(event);

            // Then
            verify(debateCacheService).cacheParticipant(1, 10, "FOR", "PARTICIPANT", "JOIN_REQUESTED");
            verify(debateCacheService, never()).addParticipantToSet(any(), any());
        }

        @Test
        void handleParticipantAccepted_shouldCacheAndAddToSet() {
            // Given
            var event = new ParticipantAcceptedEvent(102, 1, 10,
                    "Ali", "Veli", "aliveli",
                    "FOR", "PARTICIPANT", "ACCEPTED");
            when(userProfileCacheService.isCached(10)).thenReturn(true);

            // When
            listener.handleParticipantAccepted(event);

            // Then
            verify(debateCacheService).cacheParticipant(1, 10, "FOR", "PARTICIPANT", "ACCEPTED");
            verify(debateCacheService).addParticipantToSet(1, 10);
        }

        @Test
        void handleParticipantInvited_shouldCacheWithoutSetAdd() {
            // Given
            var event = new ParticipantInvitedEvent(103, 1, 10,
                    "Ali", "Veli", "aliveli",
                    "AGAINST", "PARTICIPANT", "INVITED");
            when(userProfileCacheService.isCached(10)).thenReturn(true);

            // When
            listener.handleParticipantInvited(event);

            // Then
            verify(debateCacheService).cacheParticipant(1, 10, "AGAINST", "PARTICIPANT", "INVITED");
            verify(debateCacheService, never()).addParticipantToSet(any(), any());
        }

        @Test
        void handleParticipantSideChanged_shouldUpdateSide() {
            // Given
            var event = new ParticipantSideChangedEvent(104, 1, 10, "AGAINST");

            // When
            listener.handleParticipantSideChanged(event);

            // Then
            verify(debateCacheService).updateParticipantSide(1, 10, "AGAINST");
        }

        @Test
        void handleParticipantModeratorAssigned_shouldUpdateRole() {
            // Given
            var event = new ParticipantModeratorAssignedEvent(105, 1, 10,
                    "Ali", "Veli", "aliveli", "MODERATOR");

            // When
            listener.handleParticipantModeratorAssigned(event);

            // Then
            verify(debateCacheService).updateParticipantRole(1, 10, "MODERATOR");
        }

        @Test
        void handleParticipantModeratorRemoved_shouldUpdateRole() {
            // Given
            var event = new ParticipantModeratorRemovedEvent(106, 1, 10,
                    "Ali", "Veli", "aliveli", "PARTICIPANT");

            // When
            listener.handleParticipantModeratorRemoved(event);

            // Then
            verify(debateCacheService).updateParticipantRole(1, 10, "PARTICIPANT");
        }
    }

    @Nested
    class RedisProfileCacheListenerTest {

        @Mock
        private UserProfileCacheService userProfileCacheService;

        @Mock
        private SyncErrorHandler profileErrorHandler;

        @InjectMocks
        private RedisProfileCacheListener listener;

        @BeforeEach
        void setUpProfile() {
            lenient().doAnswer(inv -> {
                ((Runnable) inv.getArgument(1)).run();
                return null;
            }).when(profileErrorHandler).handle(anyString(), any(Runnable.class));
        }

        @Test
        void handleProfileUpdated_shouldInvalidateProfile() {
            // Given
            var event = new ProfileUpdatedEvent(10, "New bio", "New edu", "avatar.jpg", "Istanbul");

            // When
            listener.handleProfileUpdated(event);

            // Then
            verify(userProfileCacheService).invalidateProfile(10);
        }
    }
}
