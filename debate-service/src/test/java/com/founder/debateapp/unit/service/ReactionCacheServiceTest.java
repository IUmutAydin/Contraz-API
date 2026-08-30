package com.founder.debateapp.unit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.ReactionType;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.exception.error.reaction.DuplicateReactionException;
import com.founder.debateapp.exception.error.reaction.ReactionNotFoundException;
import com.founder.debateapp.service.redis.ReactionCacheService;
import com.founder.debateapp.service.sync.reaction.PendingReaction;
import com.founder.debateapp.websocket.dto.ReactionSnapshot;
import com.founder.debateapp.websocket.publisher.WsPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.script.RedisScript;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReactionCacheServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private ObjectMapper objectMapper;
    @Mock private RedisScript<Long> addReactionScript;
    @Mock private RedisScript<Long> updateReactionScript;
    @Mock private RedisScript<Long> deleteReactionScript;
    @Mock private WsPublisher wsPublisher;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private SetOperations<String, Object> setOps;
    @Mock private ListOperations<String, Object> listOps;

    private ReactionCacheService service;

    private static final int DEBATE_ID = 1;
    private static final String ARG_ID = "arg-123";
    private static final int USER_ID = 42;

    @BeforeEach
    void setUp() throws Exception {
        service = new ReactionCacheService(redisTemplate, redisProperties, objectMapper,
                addReactionScript, updateReactionScript, deleteReactionScript, wsPublisher);

        lenient().when(redisProperties.getDebateTtlSeconds()).thenReturn(7200L);
        lenient().when(redisTemplate.opsForHash()).thenReturn(hashOps);
        lenient().when(redisTemplate.opsForSet()).thenReturn(setOps);
        lenient().when(redisTemplate.opsForList()).thenReturn(listOps);
        lenient().when(redisTemplate.expire(anyString(), any(Duration.class))).thenReturn(true);
        lenient().when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{}");
        lenient().when(redisTemplate.execute(any(RedisScript.class), anyList(), any())).thenReturn(null);
    }

    private ReactionRequest fireRequest() {
        return new ReactionRequest(ReactionType.FIRE);
    }

    @Test
    void addReaction_success_firstPush_shouldExecuteLuaAndExpirePendingOnce() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"ADD\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(1L);
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(1L);

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest());

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo("FIRE");
        assertThat(result.user().userId()).isEqualTo(USER_ID);
        assertThat(result.user().firstName()).isNull();
        assertThat(result.createdAt()).isNotNull();

        verify(redisTemplate).execute(eq(addReactionScript), anyList(),
                eq(ARG_ID), eq("FIRE"), eq("7200"), eq("42"));
        verify(listOps).rightPush(eq("debate:reactions:pending:1"), eq("{\"op\":\"ADD\"}"));
        verify(redisTemplate).expire(eq("debate:reactions:pending:1"), eq(Duration.ofSeconds(7200L)));
        verify(wsPublisher).publishToDebate(eq(DEBATE_ID), eq("REACTION_UPDATED"), any(ReactionSnapshot.class));
    }

    @Test
    void addReaction_duplicate_shouldThrowDuplicateReaction() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"ADD\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(1L);
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest()))
                .isInstanceOf(DuplicateReactionException.class);
    }

    @Test
    void addReaction_pendingSecondPush_shouldNotExpireAgain() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"ADD\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(2L);
        when(redisTemplate.execute(eq(addReactionScript), anyList(),
                anyString(), anyString(), anyString(), anyString())).thenReturn(1L);

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest());

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo("FIRE");

        verify(listOps).rightPush(eq("debate:reactions:pending:1"), eq("{\"op\":\"ADD\"}"));
        verify(wsPublisher).publishToDebate(eq(DEBATE_ID), eq("REACTION_UPDATED"), any(ReactionSnapshot.class));
    }
    @Test
    void updateReaction_success_shouldExecuteLuaAndPushPending() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"UPDATE\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(1L);
        when(redisTemplate.execute(eq(updateReactionScript), anyList(),
                anyString(), anyString(), anyString())).thenReturn(1L);

        var request = new ReactionRequest(ReactionType.FIRE);
        var result = service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, request);

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo("FIRE");
        assertThat(result.user().userId()).isEqualTo(USER_ID);

        verify(redisTemplate).execute(eq(updateReactionScript), anyList(), eq(ARG_ID), eq("FIRE"), anyString());
        verify(listOps).rightPush(eq("debate:reactions:pending:1"), eq("{\"op\":\"UPDATE\"}"));
        verify(wsPublisher).publishToDebate(eq(DEBATE_ID), eq("REACTION_UPDATED"), any(ReactionSnapshot.class));
    }

    @Test
    void updateReaction_notFound_shouldThrowReactionNotFound() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"UPDATE\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(1L);
        when(redisTemplate.execute(eq(updateReactionScript), anyList(),
                anyString(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest()))
                .isInstanceOf(ReactionNotFoundException.class);
    }

    @Test
    void deleteReaction_success_shouldExecuteLuaAndPushPending() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"DELETE\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(1L);
        when(redisTemplate.execute(eq(deleteReactionScript), anyList(),
                anyString(), anyString(), anyString())).thenReturn(1L);

        service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID);

        verify(redisTemplate).execute(eq(deleteReactionScript), anyList(), eq(ARG_ID), eq("42"), anyString());
        verify(listOps).rightPush(eq("debate:reactions:pending:1"), eq("{\"op\":\"DELETE\"}"));
        verify(wsPublisher).publishToDebate(eq(DEBATE_ID), eq("REACTION_UPDATED"), any(ReactionSnapshot.class));
    }

    @Test
    void deleteReaction_notFound_shouldThrowReactionNotFound() throws Exception {
        when(objectMapper.writeValueAsString(any(PendingReaction.class))).thenReturn("{\"op\":\"DELETE\"}");
        when(listOps.size("debate:reactions:pending:1")).thenReturn(1L);
        when(redisTemplate.execute(eq(deleteReactionScript), anyList(),
                anyString(), anyString(), anyString())).thenReturn(0L);

        assertThatThrownBy(() -> service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID))
                .isInstanceOf(ReactionNotFoundException.class);
    }

    @Test
    void getGroupedCounts_withData_shouldReturnOnlyRequestedArgIds() {
        ReactionType[] types = ReactionType.values();
        List<Object> fields = new ArrayList<>();
        for (String argId : List.of("arg1", "arg2")) {
            for (ReactionType t : types) {
                fields.add(argId + ":" + t.name());
            }
        }
        List<Object> values = new ArrayList<>(Collections.nCopies(fields.size(), null));
        values.set(0, 5);
        values.set(8, 3);
        values.set(9, 2);
        when(hashOps.multiGet("debate:reactions:1", fields)).thenReturn(values);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1", "arg2"));

        assertThat(result).containsOnlyKeys("arg1", "arg2");
        assertThat(result.get("arg1")).containsEntry("FIRE", 5);
        assertThat(result.get("arg2")).containsEntry("HEART", 3).containsEntry("THUMBS_UP", 2);
    }

    @Test
    void getGroupedCounts_emptyRedis_shouldReturnEmptyMap() {
        when(hashOps.multiGet(eq("debate:reactions:1"), anyList())).thenReturn(null);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1"));

        assertThat(result).isEmpty();
    }

    @Test
    void getGroupedCounts_onlyRequestedArgIdsFiltered() {
        ReactionType[] types = ReactionType.values();
        List<Object> fields = new ArrayList<>();
        for (String argId : List.of("arg1", "arg2")) {
            for (ReactionType t : types) {
                fields.add(argId + ":" + t.name());
            }
        }
        List<Object> values = new ArrayList<>(Collections.nCopies(fields.size(), null));
        values.set(7, 4);
        when(hashOps.multiGet("debate:reactions:1", fields)).thenReturn(values);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1", "arg2"));

        assertThat(result).containsOnlyKeys("arg2");
        assertThat(result.get("arg2")).containsEntry("FIRE", 4);
    }

    @Test
    void getPendingItems_success_shouldDeserialize() throws Exception {
        var pending = new PendingReaction("ADD", ARG_ID, USER_ID, "FIRE", Instant.now());
        when(listOps.range("debate:reactions:pending:1", 0, -1)).thenReturn(List.of("{\"operation\":\"ADD\"}"));
        when(objectMapper.readValue("{\"operation\":\"ADD\"}", PendingReaction.class)).thenReturn(pending);

        var result = service.getPendingItems(DEBATE_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).operation()).isEqualTo("ADD");
        assertThat(result.get(0).argumentId()).isEqualTo(ARG_ID);
    }

    @Test
    void getPendingItems_deserializeError_shouldSkipAndContinue() throws Exception {
        var pending = new PendingReaction("UPDATE", ARG_ID, USER_ID, "HEART", Instant.now());
        when(listOps.range("debate:reactions:pending:1", 0, -1))
                .thenReturn(List.of("bad-json", "{\"operation\":\"UPDATE\"}"));
        when(objectMapper.readValue("bad-json", PendingReaction.class))
                .thenThrow(new RuntimeException("parse error"));
        when(objectMapper.readValue("{\"operation\":\"UPDATE\"}", PendingReaction.class))
                .thenReturn(pending);

        var result = service.getPendingItems(DEBATE_ID);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).operation()).isEqualTo("UPDATE");
    }

    @Test
    void clearPending_positiveCount_shouldTrim() {
        service.clearPending(DEBATE_ID, 5);

        verify(listOps).trim("debate:reactions:pending:1", 5, -1);
    }

    @Test
    void clearPending_zeroOrNegative_shouldDoNothing() {
        service.clearPending(DEBATE_ID, 0);

        verify(listOps, never()).trim(anyString(), anyLong(), anyLong());
    }

    @Test
    void deleteReactionKeys_shouldBatchDeleteAllKeysAndUserHashes() {
        when(setOps.members("debate:reaction:users:1"))
                .thenReturn(Set.of((Object) "42", (Object) "99"));

        service.deleteReactionKeys(DEBATE_ID);

        verify(redisTemplate).delete(anyCollection());
    }
}
