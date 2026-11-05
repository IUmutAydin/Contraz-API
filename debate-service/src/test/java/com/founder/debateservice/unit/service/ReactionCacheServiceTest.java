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
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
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

    private ReactionProperties reactionProperties;
    private ReactionEmojiValidator reactionEmojiValidator;
    private ReactionCacheService service;

    @BeforeEach
    void setUp() {
        reactionProperties = new ReactionProperties();
        reactionEmojiValidator = new ReactionEmojiValidator(reactionProperties);
        service = new ReactionCacheService(redisTemplate, redisProperties, reactionProperties,
                reactionEmojiValidator, addReactionScript, updateReactionScript, deleteReactionScript, wsPublisher);

        lenient().when(redisProperties.getDebateTtlSeconds()).thenReturn(7200L);
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOps);
        lenient().when(hashOps.multiGet(anyString(), anyList())).thenReturn(List.of());
    }

    private List<Object> popularCounts(Integer fireCount, Integer heartCount) {
        List<Object> values = new ArrayList<>(Collections.nCopies(7, null));
        values.set(0, fireCount);
        values.set(1, heartCount);
        return values;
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
        when(hashOps.multiGet(eq(COUNTS_KEY), anyList())).thenReturn(popularCounts(3, null));

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(FIRE));

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo(FIRE);
        assertThat(result.user().userId()).isEqualTo(USER_ID);
        assertThat(result.user().firstName()).isNull();
        assertThat(result.createdAt()).isNotNull();

        var snapshot = captureSnapshot();
        assertThat(snapshot.argumentId()).isEqualTo(ARG_ID);
        assertThat(snapshot.userReaction()).isEqualTo(FIRE);
        assertThat(snapshot.reactionCounts()).containsEntry(FIRE, 3);
        verify(hashOps, never()).get(anyString(), anyString());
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
    void addReaction_nonPopularEmoji_shouldIncludeActorEmojiFromCountsHash() {
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(1L);
        when(hashOps.multiGet(eq(COUNTS_KEY), anyList())).thenReturn(popularCounts(null, null));
        when(hashOps.get(COUNTS_KEY, ARG_ID + ":" + UNICORN)).thenReturn("4");

        service.addReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(UNICORN));

        var snapshot = captureSnapshot();
        assertThat(snapshot.userReaction()).isEqualTo(UNICORN);
        assertThat(snapshot.reactionCounts()).containsEntry(UNICORN, 4);
        verify(hashOps).get(COUNTS_KEY, ARG_ID + ":" + UNICORN);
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
        when(hashOps.multiGet(eq(COUNTS_KEY), anyList())).thenReturn(popularCounts(null, 2));

        var result = service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(HEART_WITH_VS16));

        assertThat(result.type()).isEqualTo(HEART);
        assertThat(result.user().userId()).isEqualTo(USER_ID);

        var snapshot = captureSnapshot();
        assertThat(snapshot.userReaction()).isEqualTo(HEART);
        assertThat(snapshot.reactionCounts()).containsEntry(HEART, 2);
    }

    @Test
    void updateReaction_nonPopularEmoji_shouldIncludeActorEmojiFromCountsHash() {
        when(redisTemplate.execute(eq(updateReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(1L);
        when(hashOps.multiGet(eq(COUNTS_KEY), anyList())).thenReturn(popularCounts(null, null));
        when(hashOps.get(COUNTS_KEY, ARG_ID + ":" + UNICORN)).thenReturn("1");

        service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, new ReactionRequest(UNICORN));

        var snapshot = captureSnapshot();
        assertThat(snapshot.userReaction()).isEqualTo(UNICORN);
        assertThat(snapshot.reactionCounts()).containsEntry(UNICORN, 1);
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
    void deleteReaction_success_shouldExecuteLuaAndPublishNullUserReaction() {
        when(redisTemplate.execute(eq(deleteReactionScript),
                eq(List.of(STATE_KEY, COUNTS_KEY, SEALED_KEY)),
                eq(ARG_ID), eq("42"), eq("7200"))).thenReturn(1L);
        when(hashOps.multiGet(eq(COUNTS_KEY), anyList())).thenReturn(popularCounts(null, null));

        service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID);

        var snapshot = captureSnapshot();
        assertThat(snapshot.argumentId()).isEqualTo(ARG_ID);
        assertThat(snapshot.userReaction()).isNull();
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
    void getGroupedCounts_shouldRequestPopularEmojisPerArgumentInOrder() {
        List<Object> fields = new ArrayList<>();
        for (String argId : List.of("arg1", "arg2")) {
            for (String emoji : reactionProperties.getPopular()) {
                fields.add(argId + ":" + emoji);
            }
        }
        List<Object> values = new ArrayList<>(Collections.nCopies(fields.size(), null));
        values.set(0, 5);
        values.set(7, 3);
        values.set(8, 2);
        when(hashOps.multiGet(COUNTS_KEY, fields)).thenReturn(values);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1", "arg2"));

        assertThat(result).containsOnlyKeys("arg1", "arg2");
        assertThat(result.get("arg1")).containsEntry(FIRE, 5);
        assertThat(result.get("arg2")).containsEntry(FIRE, 3).containsEntry(HEART, 2);
    }

    @Test
    void getGroupedCounts_customPopularList_shouldUseConfiguredEmojis() {
        reactionProperties.setPopular(List.of(UNICORN));
        List<Object> values = new ArrayList<>(List.of((Object) 4));
        when(hashOps.multiGet(COUNTS_KEY, List.of("arg1:" + UNICORN))).thenReturn(values);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1"));

        assertThat(result.get("arg1")).containsEntry(UNICORN, 4);
    }

    @Test
    void getGroupedCounts_emptyRedis_shouldReturnEmptyMap() {
        when(hashOps.multiGet(eq(COUNTS_KEY), anyList())).thenReturn(null);

        assertThat(service.getGroupedCounts(DEBATE_ID, List.of("arg1"))).isEmpty();
    }

    @Test
    void getGroupedCounts_emptyArgIds_shouldReturnEmptyMapWithoutRedis() {
        assertThat(service.getGroupedCounts(DEBATE_ID, List.of())).isEmpty();

        verify(hashOps, never()).multiGet(anyString(), anyList());
    }

    @Test
    void getGroupedCounts_emptyPopularList_shouldReturnEmptyMap() {
        reactionProperties.setPopular(List.of());

        assertThat(service.getGroupedCounts(DEBATE_ID, List.of("arg1"))).isEmpty();

        verify(hashOps, never()).multiGet(anyString(), anyList());
    }

    @Test
    void getReactionState_validEntries_shouldParseEmojiKeysTypesAndTimestamps() {
        var first = Instant.ofEpochMilli(1730000000000L);
        var second = Instant.ofEpochMilli(1730000001000L);
        Map<Object, Object> raw = new LinkedHashMap<>();
        raw.put("arg1:10", FIRE + "|" + first.toEpochMilli());
        raw.put("arg2:20", HEART + "|" + second.toEpochMilli());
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
        Map<Object, Object> raw = new LinkedHashMap<>();
        raw.put("noSeparator", FIRE + "|1730000000000");
        raw.put("arg1:notANumber", FIRE + "|1730000000000");
        raw.put("arg2:20", "FIREWithoutTimestamp");
        raw.put("arg3:30", FIRE + "|notALong");
        raw.put("arg4:40", HEART + "|1730000000000");
        when(hashOps.entries(STATE_KEY)).thenReturn(raw);

        var state = service.getReactionState(DEBATE_ID);

        assertThat(state.skippedCount()).isEqualTo(4);
        assertThat(state.entries()).containsOnlyKeys(new ReactionKey("arg4", 40));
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
