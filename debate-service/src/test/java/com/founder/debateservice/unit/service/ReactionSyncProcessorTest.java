package com.founder.debateservice.unit.service;

import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.MongoUserProfileRepository;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import com.founder.debateservice.service.sync.reaction.PendingReaction;
import com.founder.debateservice.service.sync.reaction.ReactionSyncProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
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
    @Mock private MongoUserProfileRepository userProfileRepository;
    @Mock private DocumentMapper documentMapper;

    @InjectMocks private ReactionSyncProcessor processor;

    @Test
    void finalFlush_emptyPending_shouldCleanKeys() {
        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of());

        processor.finalFlush(1);

        verify(reactionCacheService).deleteReactionKeys(1);
        verifyNoInteractions(reactionService);
    }

    @Test
    void finalFlush_addOnly_shouldBulkSave() {
        var now = Instant.now();
        var item1 = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var item2 = new PendingReaction("ADD", "arg2", 20, "FIRE", now);
        var item3 = new PendingReaction("ADD", "arg3", 30, "HEART", now);
        var profile1 = UserProfileDocument.builder().userId(10).firstName("A").build();
        var profile2 = UserProfileDocument.builder().userId(20).firstName("B").build();
        var profile3 = UserProfileDocument.builder().userId(30).firstName("C").build();
        var embed1 = UserEmbed.builder().userId(10).firstName("A").build();
        var embed2 = UserEmbed.builder().userId(20).firstName("B").build();
        var embed3 = UserEmbed.builder().userId(30).firstName("C").build();

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item1, item2, item3));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile1, profile2, profile3));
        when(documentMapper.toUserEmbed(profile1)).thenReturn(embed1);
        when(documentMapper.toUserEmbed(profile2)).thenReturn(embed2);
        when(documentMapper.toUserEmbed(profile3)).thenReturn(embed3);

        processor.finalFlush(1);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(reactionService).bulkSave(captor.capture());
        @SuppressWarnings("unchecked")
        var saved = (List<DebateReactionDocument>) captor.getValue();
        assertThat(saved).hasSize(3);
        assertThat(saved.get(0).getArgumentId()).isEqualTo("arg1");
        assertThat(saved.get(0).getUser().getUserId()).isEqualTo(10);
        assertThat(saved.get(1).getArgumentId()).isEqualTo("arg2");
        assertThat(saved.get(2).getArgumentId()).isEqualTo("arg3");

        verify(reactionService, never()).bulkUpdateType(anyInt(), anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
        verify(reactionCacheService).clearPending(1, 3);
        verify(reactionCacheService).deleteReactionKeys(1);
    }

    @Test
    void finalFlush_updateOnly_shouldBulkUpdate() {
        var item1 = new PendingReaction("UPDATE", "arg1", 10, "HEART", Instant.now());
        var item2 = new PendingReaction("UPDATE", "arg2", 20, "FIRE", Instant.now());

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item1, item2));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of());

        processor.finalFlush(1);

        verify(reactionService).bulkUpdateType(eq(1), anyList());
        verify(reactionService, never()).bulkSave(anyList());
        verify(reactionService, never()).bulkDelete(anyInt(), anyList());
        verify(reactionCacheService).clearPending(1, 2);
        verify(reactionCacheService).deleteReactionKeys(1);
    }

    @Test
    void finalFlush_deleteOnly_shouldBulkDelete() {
        var item1 = new PendingReaction("DELETE", "arg1", 10, null, Instant.now());
        var item2 = new PendingReaction("DELETE", "arg2", 20, null, Instant.now());

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item1, item2));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of());

        processor.finalFlush(1);

        verify(reactionService).bulkDelete(eq(1), anyList());
        verify(reactionService, never()).bulkSave(anyList());
        verify(reactionService, never()).bulkUpdateType(anyInt(), anyList());
        verify(reactionCacheService).clearPending(1, 2);
        verify(reactionCacheService).deleteReactionKeys(1);
    }

    @Test
    void finalFlush_mixedOperations_shouldBulkAll() {
        var now = Instant.now();
        var addOp = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var updateOp = new PendingReaction("UPDATE", "arg2", 20, "HEART", now);
        var deleteOp = new PendingReaction("DELETE", "arg3", 30, null, now);
        var profile = UserProfileDocument.builder().userId(10).firstName("A").build();
        var embed = UserEmbed.builder().userId(10).firstName("A").build();

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(addOp, updateOp, deleteOp));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile));
        when(documentMapper.toUserEmbed(profile)).thenReturn(embed);

        processor.finalFlush(1);

        verify(reactionService).bulkSave(anyList());
        verify(reactionService).bulkUpdateType(eq(1), anyList());
        verify(reactionService).bulkDelete(eq(1), anyList());
        verify(reactionCacheService).clearPending(1, 3);
        verify(reactionCacheService).deleteReactionKeys(1);
    }

    @Test
    void finalFlush_addWithMissingUser_shouldUseFallbackEmbed() {
        var now = Instant.now();
        var item = new PendingReaction("ADD", "arg1", 99, "LIKE", now);

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of());

        processor.finalFlush(1);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(reactionService).bulkSave(captor.capture());
        @SuppressWarnings("unchecked")
        var saved = (List<DebateReactionDocument>) captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getUser().getUserId()).isEqualTo(99);
        assertThat(saved.get(0).getUser().getFirstName()).isNull();
    }

    @Test
    void finalFlush_unknownOperation_shouldSkipAndLog() {
        var now = Instant.now();
        var unknown = new PendingReaction("UNKNOWN", "arg1", 10, "LIKE", now);
        var addOp = new PendingReaction("ADD", "arg2", 20, "FIRE", now);
        var profile = UserProfileDocument.builder().userId(20).firstName("B").build();
        var embed = UserEmbed.builder().userId(20).firstName("B").build();

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(unknown, addOp));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile));
        when(documentMapper.toUserEmbed(profile)).thenReturn(embed);

        processor.finalFlush(1);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(reactionService).bulkSave(captor.capture());
        @SuppressWarnings("unchecked")
        var saved = (List<DebateReactionDocument>) captor.getValue();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getArgumentId()).isEqualTo("arg2");

        verify(reactionCacheService).clearPending(1, 2);
    }

    @Test
    void finalFlush_duplicateUsers_shouldResolveOnce() {
        var now = Instant.now();
        var item1 = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var item2 = new PendingReaction("ADD", "arg2", 10, "FIRE", now);
        var item3 = new PendingReaction("ADD", "arg3", 10, "HEART", now);
        var profile = UserProfileDocument.builder().userId(10).firstName("A").build();
        var embed = UserEmbed.builder().userId(10).firstName("A").build();

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item1, item2, item3));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile));
        when(documentMapper.toUserEmbed(profile)).thenReturn(embed);

        processor.finalFlush(1);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(reactionService).bulkSave(captor.capture());
        @SuppressWarnings("unchecked")
        var saved = (List<DebateReactionDocument>) captor.getValue();
        assertThat(saved).hasSize(3);
        assertThat(saved.get(0).getUser().getUserId()).isEqualTo(10);
        assertThat(saved.get(1).getUser().getUserId()).isEqualTo(10);
        assertThat(saved.get(2).getUser().getUserId()).isEqualTo(10);
    }

    @Test
    void finalFlush_shouldClearPendingBeforeDeleteKeys() {
        var now = Instant.now();
        var item = new PendingReaction("UPDATE", "arg1", 10, "HEART", now);

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of());

        processor.finalFlush(1);

        InOrder inOrder = inOrder(reactionCacheService);
        inOrder.verify(reactionCacheService).clearPending(1, 1);
        inOrder.verify(reactionCacheService).deleteReactionKeys(1);
    }

    @Test
    void finalFlush_samePendingSetFlushedTwice_shouldPersistIdenticalUpsertData() {
        var now = Instant.now();
        var item = new PendingReaction("ADD", "arg1", 10, "LIKE", now);
        var profile = UserProfileDocument.builder().userId(10).firstName("A").build();
        var embed = UserEmbed.builder().userId(10).firstName("A").build();

        when(reactionCacheService.getPendingItems(1)).thenReturn(List.of(item));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(profile));
        when(documentMapper.toUserEmbed(profile)).thenReturn(embed);

        processor.finalFlush(1);
        processor.finalFlush(1);

        var captor = ArgumentCaptor.forClass(List.class);
        verify(reactionService, times(2)).bulkSave(captor.capture());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<DebateReactionDocument>> typedCaptor =
                (ArgumentCaptor<List<DebateReactionDocument>>) (ArgumentCaptor<?>) captor;
        var batches = typedCaptor.getAllValues();
        assertThat(batches).hasSize(2);
        var first = batches.get(0);
        var second = batches.get(1);
        assertThat(second).hasSameSizeAs(first);
        for (int i = 0; i < first.size(); i++) {
            assertThat(second.get(i).getArgumentId()).isEqualTo(first.get(i).getArgumentId());
            assertThat(second.get(i).getUser().getUserId()).isEqualTo(first.get(i).getUser().getUserId());
            assertThat(second.get(i).getType()).isEqualTo(first.get(i).getType());
            assertThat(second.get(i).getCreatedAt()).isEqualTo(first.get(i).getCreatedAt());
        }
        verify(reactionCacheService, times(2)).clearPending(1, 1);
        verify(reactionCacheService, times(2)).deleteReactionKeys(1);
    }
}
