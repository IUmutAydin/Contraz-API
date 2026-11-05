package com.founder.debateservice.unit.service;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.dto.request.debate.ReactionRequest;
import com.founder.debateservice.exception.error.reaction.ReactionException;
import com.founder.debateservice.properties.ReactionProperties;
import com.founder.debateservice.service.redis.ReactionCacheService;
import com.founder.debateservice.service.redis.ReactionEmojiValidator;
import com.founder.debateservice.service.sync.reaction.ReactionKey;
import com.founder.debateservice.service.sync.reaction.StateEntry;
import com.founder.debateservice.websocket.dto.ReactionSnapshot;
import com.founder.debateservice.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReactionCacheServiceTest {

    private static final int DEBATE_ID = 1;
    private static final String ARG_ID = "550e8400-e29b-41d4-a716-446655440000";
    private static final int USER_ID = 42;
    private static final String STATE_KEY = "debate:reaction:state:1";
    private static final String COUNTS_KEY = "debate:reactions:1";
    private static final String SEALED_KEY = "debate:reactions:sealed:1";

    private static final String FIRE = "\uD83D\uDD25";
    private static final String HEART = "\u2764";
    private static final String HEART_WITH_VS16 = "\u2764\uFE0F";
    private static final String THUMBS_UP = "\uD83D\uDC4D";
    private static final String UNICORN = "\uD83E\uDD84";

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private RedisScript<Long> addReactionScript;
    @Mock private RedisScript<Long> updateReactionScript;
    @Mock private RedisScript<Long> deleteReactionScript;
    @Mock private WsPublisher wsPublisher;
    @Mock private HashOperations<String, Object, Object> hashOps;

    private ReactionCacheService service;

    @BeforeEach
    void setUp() {
        service = new ReactionCacheService(redisTemplate, redisProperties, new ReactionProperties(),
                new ReactionEmojiValidator(), addReactionScript, updateReactionScript, deleteReactionScript,
                wsPublisher);

        lenient().when(redisProperties.getDebateTtlSeconds()).thenReturn(7200L);
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOps);
        lenient().when(hashOps.entries(anyString())).thenReturn(Map.of());
    }

    private Map<Object, Object> countsHash(String... fieldValuePairs) {
        Map<Object, Object> entries = new LinkedHashMap<>();
        for (int i = 0; i < fieldValuePairs.length; i += 2) {
            entries.put(fieldValuePairs[i], fieldValuePairs[i + 1]);
        }
        return entries;
    }

    private ReactionSnapshot captureSnapshot() {
        var captor = ArgumentCaptor.forClass(ReactionSnapshot.class);
        verify(wsPublisher).publishToDebate(eq(DEBATE_ID), eq("REACTION_UPDATED"), captor.capture());
        return captor.getValue();
    }

    @Test
    void addReaction_success_shouldExecuteLuaOnReactionKeysAndPublishSnapshot() {
        when(redisTemplate.execute(eq(addReactionScript),
                eq(List.of(STATE_KEY, COUNTS_KEY, SEALED_KEY)),
                eq(ARG_ID), eq(FIRE), eq("42"), anyString(), eq("7200"), eq("4096"))).thenReturn(1L);
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(ARG_ID + ":" + FIRE, "3"));

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE));

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo(FIRE);
        assertThat(result.user().userId()).isEqualTo(USER_ID);
        assertThat(result.user().firstName()).isNull();
        assertThat(result.createdAt()).isNotNull();

        var snapshot = captureSnapshot();
        assertThat(snapshot.argumentId()).isEqualTo(ARG_ID);
        assertThat(snapshot.actorUserId()).isEqualTo(USER_ID);
        assertThat(snapshot.actorEmoji()).isEqualTo(FIRE);
        assertThat(snapshot.reactionCounts()).containsExactly(Map.entry(FIRE, 3));
    }

    @Test
    void addReaction_normalizesVariationSelectorBeforeWritingState() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(1L);

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(HEART_WITH_VS16));

        assertThat(result.type()).isEqualTo(HEART);
        verify(redisTemplate).execute(eq(addReactionScript), anyList(),
                eq(ARG_ID), eq(HEART), eq("42"), anyString(), eq("7200"), eq("4096"));
    }

    @Test
    void addReaction_nonPopularEmoji_shouldPublishItFromTheSameCountsRead() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(1L);
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(
                ARG_ID + ":" + FIRE, "2",
                ARG_ID + ":" + UNICORN, "4"));

        service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(UNICORN));

        var snapshot = captureSnapshot();
        assertThat(snapshot.actorUserId()).isEqualTo(USER_ID);
        assertThat(snapshot.actorEmoji()).isEqualTo(UNICORN);
        assertThat(snapshot.reactionCounts()).containsEntry(UNICORN, 4).containsEntry(FIRE, 2);
        verify(redisTemplate).opsForHash();
        verify(hashOps, never()).get(anyString(), anyString());
        verify(hashOps, never()).multiGet(anyString(), anyList());
    }

    @Test
    void addReaction_duplicate_shouldThrowAlreadyExistsAndNotPublish() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE)))
                .isInstanceOf(ReactionException.class);

        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void addReaction_sealed_shouldSilentlyReturnResponseWithoutPublish() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(-1L);

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE));

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo(FIRE);
        assertThat(result.user().userId()).isEqualTo(USER_ID);
        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void addReaction_capReached_shouldSilentlyReturnResponseWithoutPublish() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(3L);

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE));

        assertThat(result.type()).isEqualTo(FIRE);
        assertThat(result.user().userId()).isEqualTo(USER_ID);
        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void addReaction_nullLuaResult_shouldThrowAlreadyExists() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(null);

        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE)))
                .isInstanceOf(ReactionException.class);
    }

    @Test
    void addReaction_invalidEmoji_shouldThrowWithoutTouchingRedis() {
        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE + THUMBS_UP)))
                .isInstanceOf(ReactionException.class);

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void updateReaction_success_shouldExecuteLuaAndPublishNewType() {
        when(redisTemplate.execute(eq(updateReactionScript),
                eq(List.of(STATE_KEY, COUNTS_KEY, SEALED_KEY)),
                eq(ARG_ID), eq(HEART), eq("42"), eq("7200"))).thenReturn(1L);
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(ARG_ID + ":" + HEART, "2"));

        var result = service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(HEART_WITH_VS16));

        assertThat(result.type()).isEqualTo(HEART);
        assertThat(result.user().userId()).isEqualTo(USER_ID);

        var snapshot = captureSnapshot();
        assertThat(snapshot.actorUserId()).isEqualTo(USER_ID);
        assertThat(snapshot.actorEmoji()).isEqualTo(HEART);
        assertThat(snapshot.reactionCounts()).containsEntry(HEART, 2);
    }

    @Test
    void updateReaction_nonPopularEmoji_shouldPublishItFromTheSameCountsRead() {
        when(redisTemplate.execute(eq(updateReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(1L);
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(ARG_ID + ":" + UNICORN, "1"));

        service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(UNICORN));

        var snapshot = captureSnapshot();
        assertThat(snapshot.actorUserId()).isEqualTo(USER_ID);
        assertThat(snapshot.actorEmoji()).isEqualTo(UNICORN);
        assertThat(snapshot.reactionCounts()).containsEntry(UNICORN, 1);
        verify(hashOps, never()).get(anyString(), anyString());
    }

    @Test
    void updateReaction_notFound_shouldThrowReactionNotFound() {
        when(redisTemplate.execute(eq(updateReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(HEART)))
                .isInstanceOf(ReactionException.class);

        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void updateReaction_sealed_shouldSilentlyReturnResponseWithoutPublish() {
        when(redisTemplate.execute(eq(updateReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(-1L);

        var result = service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(HEART));

        assertThat(result.type()).isEqualTo(HEART);
        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void updateReaction_invalidEmoji_shouldThrowWithoutTouchingRedis() {
        assertThatThrownBy(() -> service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest("|")))
                .isInstanceOf(ReactionException.class);

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void deleteReaction_success_shouldPublishActorWithNullEmoji() {
        when(redisTemplate.execute(eq(deleteReactionScript),
                eq(List.of(STATE_KEY, COUNTS_KEY, SEALED_KEY)),
                eq(ARG_ID), eq("42"), eq("7200"))).thenReturn(1L);
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash());

        service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID);

        var snapshot = captureSnapshot();
        assertThat(snapshot.argumentId()).isEqualTo(ARG_ID);
        assertThat(snapshot.actorUserId()).isEqualTo(USER_ID);
        assertThat(snapshot.actorEmoji()).isNull();
        assertThat(snapshot.reactionCounts()).isEmpty();
        verify(hashOps, never()).get(anyString(), anyString());
    }

    @Test
    void deleteReaction_notFound_shouldThrowReactionNotFound() {
        when(redisTemplate.execute(eq(deleteReactionScript), anyList(),
                anyString(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID))
                .isInstanceOf(ReactionException.class);

        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void deleteReaction_sealed_shouldSilentlyReturnWithoutPublish() {
        when(redisTemplate.execute(eq(deleteReactionScript), anyList(),
                anyString(), anyString(), anyString())).thenReturn(-1L);

        service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID);

        verify(wsPublisher, never()).publishToDebate(any(), anyString(), any());
    }

    @Test
    void getGroupedCounts_shouldReturnEveryEmojiOfRequestedArguments() {
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(
                "arg1:" + FIRE, "3",
                "arg1:" + HEART, "1",
                "arg2:" + UNICORN, "2",
                "arg3:" + FIRE, "5"));

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1", "arg2"));

        assertThat(result).containsOnlyKeys("arg1", "arg2");
        assertThat(result.get("arg1")).containsEntry(FIRE, 3).containsEntry(HEART, 1);
        assertThat(result.get("arg2")).containsEntry(UNICORN, 2);
    }

    @Test
    void getGroupedCounts_zeroCountCells_shouldBeFiltered() {
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(
                "arg1:" + FIRE, "0",
                "arg1:" + HEART, "2"));

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1"));

        assertThat(result.get("arg1")).containsEntry(HEART, 2);
        assertThat(result.get("arg1")).doesNotContainKey(FIRE);
    }

    @Test
    void getGroupedCounts_argumentWithOnlyZeroCounts_shouldNotAppear() {
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(
                "arg1:" + FIRE, "0",
                "arg2:" + HEART, "1"));

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1", "arg2"));

        assertThat(result).containsOnlyKeys("arg2");
    }

    @Test
    void getGroupedCounts_malformedFieldAndUnparseableValue_shouldBeSkipped() {
        when(hashOps.entries(COUNTS_KEY)).thenReturn(countsHash(
                "noSeparator", "3",
                ":5", "2",
                "arg1:" + FIRE, "oops",
                "arg1:" + HEART, "1"));

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1"));

        assertThat(result).containsOnlyKeys("arg1");
        assertThat(result.get("arg1")).containsExactly(Map.entry(HEART, 1));
    }

    @Test
    void getGroupedCounts_emptyHash_shouldReturnEmptyMap() {
        when(hashOps.entries(COUNTS_KEY)).thenReturn(Map.of());

        assertThat(service.getGroupedCounts(DEBATE_ID, List.of("arg1"))).isEmpty();
    }

    @Test
    void getGroupedCounts_emptyArgIds_shouldReturnEmptyMapWithoutRedis() {
        assertThat(service.getGroupedCounts(DEBATE_ID, List.of())).isEmpty();

        verifyNoInteractions(hashOps);
    }

    @Test
    void getGroupedCounts_nullArgIds_shouldReturnEmptyMapWithoutRedis() {
        assertThat(service.getGroupedCounts(DEBATE_ID, null)).isEmpty();

        verifyNoInteractions(hashOps);
    }

    @Test
    void getReactionState_validEntries_shouldParseEmojiKeysTypesAndTimestamps() {
        var first = Instant.ofEpochMilli(1730000000000L);
        var second = Instant.ofEpochMilli(1730000001000L);
        Map<Object, Object> raw = countsHash(
                "arg1:10", FIRE + "|" + first.toEpochMilli(),
                "arg2:20", HEART + "|" + second.toEpochMilli());
        when(hashOps.entries(STATE_KEY)).thenReturn(raw);

        var state = service.getReactionState(DEBATE_ID);

        assertThat(state.skippedCount()).isZero();
        assertThat(state.entries()).hasSize(2);
        assertThat(state.entries().get(new ReactionKey("arg1", 10)))
                .isEqualTo(new StateEntry(FIRE, first));
        assertThat(state.entries().get(new ReactionKey("arg2", 20)))
                .isEqualTo(new StateEntry(HEART, second));
    }

    @Test
    void getReactionState_emptyHash_shouldReturnEmptyState() {
        when(hashOps.entries(STATE_KEY)).thenReturn(Map.of());

        var state = service.getReactionState(DEBATE_ID);

        assertThat(state.entries()).isEmpty();
        assertThat(state.skippedCount()).isZero();
    }

    @Test
    void getReactionState_malformedEntries_shouldSkipAndCountThem() {
        Map<Object, Object> raw = countsHash(
                "noSeparator", FIRE + "|1730000000000",
                "arg1:notANumber", FIRE + "|1730000000000",
                "arg2:20", "FIREWithoutTimestamp",
                "arg3:30", FIRE + "|notALong",
                "arg4:40", HEART + "|1730000000000");
        when(hashOps.entries(STATE_KEY)).thenReturn(raw);

        var state = service.getReactionState(DEBATE_ID);

        assertThat(state.skippedCount()).isEqualTo(4);
        assertThat(state.entries()).containsOnlyKeys(new ReactionKey("arg4", 40));
    }

    @Test
    void getMyReactions_existingEntry_shouldMapTypeByArgument() {
        when(hashOps.multiGet(STATE_KEY, List.of("arg1:" + USER_ID, "arg2:" + USER_ID)))
                .thenReturn(Arrays.asList(FIRE + "|1730000000000", null));

        var result = service.getMyReactions(DEBATE_ID, List.of("arg2", "arg1"), USER_ID);

        assertThat(result).containsExactly(Map.entry("arg1", FIRE));
        verify(hashOps).multiGet(STATE_KEY, List.of("arg1:" + USER_ID, "arg2:" + USER_ID));
        verify(hashOps, never()).entries(STATE_KEY);
    }

    @Test
    void getMyReactions_malformedAndMissingValues_shouldBeSkipped() {
        when(hashOps.multiGet(STATE_KEY, List.of(
                "arg1:" + USER_ID, "arg2:" + USER_ID, "arg3:" + USER_ID)))
                .thenReturn(Arrays.asList(null, "noSeparator", HEART + "|1730000000000"));

        var result = service.getMyReactions(DEBATE_ID, List.of("arg1", "arg2", "arg3"), USER_ID);

        assertThat(result).containsExactly(Map.entry("arg3", HEART));
    }

    @Test
    void getMyReactions_nullRedisValues_shouldReturnEmptyMap() {
        when(hashOps.multiGet(STATE_KEY, List.of("arg1:" + USER_ID))).thenReturn(null);

        assertThat(service.getMyReactions(DEBATE_ID, List.of("arg1"), USER_ID)).isEmpty();
    }

    @Test
    void getMyReactions_emptyArgIds_shouldReturnEmptyMapWithoutRedis() {
        assertThat(service.getMyReactions(DEBATE_ID, List.of(), USER_ID)).isEmpty();

        verifyNoInteractions(hashOps);
    }

    @Test
    void deleteReactionKeys_shouldDeleteStateAndCountsButKeepSeal() {
        service.deleteReactionKeys(DEBATE_ID);

        @SuppressWarnings({"unchecked", "rawtypes"})
        ArgumentCaptor<Collection<String>> captor =
                ArgumentCaptor.forClass((Class) Collection.class);
        verify(redisTemplate).delete(captor.capture());

        assertThat(captor.getValue())
                .containsExactly(STATE_KEY, COUNTS_KEY)
                .doesNotContain(SEALED_KEY);
    }
}
