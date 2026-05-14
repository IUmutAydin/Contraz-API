package com.founder.debateapp.unit.service;

import com.founder.debateapp.document.debate.DebateReactionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.event.sync.DebateCancelledEvent;
import com.founder.debateapp.event.sync.DebateCompletedEvent;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.redis.DebateCacheService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import com.founder.debateapp.service.sync.SyncErrorHandler;
import com.founder.debateapp.service.sync.reaction.PendingReaction;
import com.founder.debateapp.service.sync.reaction.ReactionSyncProcessor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReactionSyncProcessorTest {

    @Mock private ReactionCacheService reactionCacheService;
    @Mock private ReactionService reactionService;
    @Mock private DebateDocumentHelper helper;
    @Mock private DebateCacheService debateCacheService;

    @InjectMocks private ReactionSyncProcessor processor;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(processor, "syncErrorHandler", new SyncErrorHandler());
    }

    @Test
    void flushPendingReactions_emptyLiveIds_shouldDoNothing() {
        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of());

        processor.flushPendingReactions();

        verifyNoInteractions(reactionCacheService);
        verify(reactionCacheService, never()).getPendingItems(anyInt());
    }

    @Test
    void flushPendingReactions_nullLiveIds_shouldDoNothing() {
        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(null);

        processor.flushPendingReactions();

        verify(reactionCacheService, never()).getPendingItems(anyInt());
    }

    @Test
    void flushPendingReactions_twoLiveDebates_shouldFlushBoth() {
        var now = Instant.now();
        var pendingAdd = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var userEmbed = UserEmbed.builder().userId(10).firstName("John").lastName("Doe").build();

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1, 2));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pendingAdd));
        when(reactionCacheService.getPendingItems(2)).thenReturn(List.of(pendingAdd));
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);

        processor.flushPendingReactions();

        verify(reactionService, times(2)).save(any(DebateReactionDocument.class));
    }

    @Test
    void flushForDebate_addOperation_shouldCallSave() {
        var now = Instant.now();
        var pending = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var userEmbed = UserEmbed.builder().userId(10).firstName("John").lastName("Doe").build();

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);

        processor.flushPendingReactions();

        var captor = ArgumentCaptor.forClass(DebateReactionDocument.class);
        verify(reactionService).save(captor.capture());
        var doc = captor.getValue();
        assertThat(doc.getArgumentId()).isEqualTo("arg1");
        assertThat(doc.getSession().getDebateId()).isEqualTo(1);
        assertThat(doc.getUser().getUserId()).isEqualTo(10);
        assertThat(doc.getType()).isEqualTo("LIKE");
        assertThat(doc.getCreatedAt()).isEqualTo(now);
        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_updateOperation_shouldCallUpdateType() {
        var pending = new PendingReaction("UPDATE", "arg1", 10, "HEART", Instant.now());

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));

        processor.flushPendingReactions();

        verify(reactionService).updateType(1, "arg1", 10, "HEART");
        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_deleteOperation_shouldCallDelete() {
        var pending = new PendingReaction("DELETE", "arg1", 10, null, Instant.now());

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));

        processor.flushPendingReactions();

        verify(reactionService).delete(1, "arg1", 10);
        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_mixedOperations_shouldApplyAllInOrder() {
        var now = Instant.now();
        var addOp = new PendingReaction("ADD", "arg1", 10, "FIRE", now);
        var updateOp = new PendingReaction("UPDATE", "arg2", 20, "HEART", now);
        var deleteOp = new PendingReaction("DELETE", "arg3", 30, null, now);
        var userEmbed = UserEmbed.builder().userId(10).build();

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(addOp, updateOp, deleteOp));
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);

        processor.flushPendingReactions();

        InOrder saveOrder = inOrder(reactionService);
        saveOrder.verify(reactionService).save(any(DebateReactionDocument.class));
        saveOrder.verify(reactionService).updateType(1, "arg2", 20, "HEART");
        saveOrder.verify(reactionService).delete(1, "arg3", 30);
        verify(reactionCacheService).clearPending(1, 3);
    }

    @Test
    void flushForDebate_addThrows_shouldBreakAndKeepPending() {
        var now = Instant.now();
        var addOp = new PendingReaction("ADD", "arg1", 10, "FIRE", now);
        var updateOp = new PendingReaction("UPDATE", "arg2", 20, "HEART", now);

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(addOp, updateOp));
        when(helper.resolveUserEmbed(10)).thenThrow(new RuntimeException("boom"));

        processor.flushPendingReactions();

        verify(reactionService, never()).updateType(any(), any(), any(), any());
        verify(reactionCacheService, never()).clearPending(anyInt(), anyLong());
    }

    @Test
    void flushForDebate_partialSuccessBeforeBreak_shouldClearOnlySucceeded() {
        var now = Instant.now();
        var addOp1 = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var addOp2 = new PendingReaction("ADD", "arg2", 20, "FIRE", now);
        var updateOp = new PendingReaction("UPDATE", "arg3", 30, "HEART", now);
        var userEmbed10 = UserEmbed.builder().userId(10).build();

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(addOp1, addOp2, updateOp));
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed10);
        when(helper.resolveUserEmbed(20)).thenThrow(new RuntimeException("boom"));

        processor.flushPendingReactions();

        verify(reactionService, times(1)).save(any(DebateReactionDocument.class));
        verify(reactionService, never()).updateType(any(), any(), any(), any());
        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_retryAfterFailure_shouldSucceed() {
        var now = Instant.now();
        var addOp = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var userEmbed = UserEmbed.builder().userId(10).build();

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(addOp));
        when(helper.resolveUserEmbed(10))
                .thenThrow(new RuntimeException("boom"))
                .thenReturn(userEmbed);

        processor.flushPendingReactions();
        verify(reactionService, never()).save(any());
        verify(reactionCacheService, never()).clearPending(anyInt(), anyLong());

        processor.flushPendingReactions();
        verify(reactionService).save(any(DebateReactionDocument.class));
        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_expiredItem_shouldEvictWithoutProcessing() {
        var expiredTime = Instant.now().minus(Duration.ofMinutes(6));
        var pending = new PendingReaction("ADD", "arg1", 10, "LIKE", expiredTime);

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));

        processor.flushPendingReactions();

        verify(reactionService, never()).save(any());
        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_expiredItemSkipsThenProcessRemaining() {
        var expiredTime = Instant.now().minus(Duration.ofMinutes(6));
        var now = Instant.now();
        var expired = new PendingReaction("ADD", "arg1", 10, "LIKE", expiredTime);
        var valid = new PendingReaction("UPDATE", "arg2", 20, "HEART", now);

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(expired, valid));

        processor.flushPendingReactions();

        verify(reactionService, never()).save(any());
        verify(reactionService).updateType(1, "arg2", 20, "HEART");
        verify(reactionCacheService).clearPending(1, 2);
    }

    @Test
    void flushForDebate_duplicateKeyOnAdd_shouldTreatAsIdempotent() {
        var now = Instant.now();
        var pending = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var userEmbed = UserEmbed.builder().userId(10).build();

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);
        doThrow(new DuplicateKeyException("dup"))
                .when(reactionService).save(any(DebateReactionDocument.class));

        processor.flushPendingReactions();

        verify(reactionCacheService).clearPending(1, 1);
    }

    @Test
    void flushForDebate_emptyPending_shouldReturnEarly() {
        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of());

        processor.flushPendingReactions();

        verify(reactionCacheService, never()).clearPending(anyInt(), anyLong());
        verifyNoInteractions(reactionService);
    }

    @Test
    void flushForDebate_alreadyFlushing_shouldSkip() {
        @SuppressWarnings("unchecked")
        Set<Integer> flushing = (Set<Integer>) ReflectionTestUtils.getField(processor, "flushing");
        flushing.add(1);

        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));

        processor.flushPendingReactions();

        verify(reactionCacheService, never()).getPendingItems(anyInt());
    }

    @Test
    void flushForDebate_exception_shouldRemoveFromFlushingSet() {
        when(debateCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(reactionCacheService.getPendingItems(1)).thenThrow(new RuntimeException("redis down"));

        processor.flushPendingReactions();

        @SuppressWarnings("unchecked")
        Set<Integer> flushing = (Set<Integer>) ReflectionTestUtils.getField(processor, "flushing");
        assertThat(flushing).isEmpty();
    }

    @Test
    void handleDebateCompleted_shouldFlushAndDeleteKeys() {
        var now = Instant.now();
        var pending = new PendingReaction("ADD", "arg1", 10, "FIRE", now);
        var userEmbed = UserEmbed.builder().userId(10).build();

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));
        when(helper.resolveUserEmbed(10)).thenReturn(userEmbed);

        processor.handleDebateCompleted(new DebateCompletedEvent(1, "COMPLETED", now));

        verify(reactionService).save(any(DebateReactionDocument.class));
        verify(reactionCacheService).clearPending(1, 1);
        verify(reactionCacheService).deleteReactionKeys(1);
    }

    @Test
    void handleDebateCancelled_shouldFlushAndDeleteKeys() {
        var pending = new PendingReaction("DELETE", "arg1", 10, null, Instant.now());

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(pending));

        processor.handleDebateCancelled(new DebateCancelledEvent(1, "CANCELLED"));

        verify(reactionService).delete(1, "arg1", 10);
        verify(reactionCacheService).clearPending(1, 1);
        verify(reactionCacheService).deleteReactionKeys(1);
    }
}
