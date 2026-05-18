// ReactionCacheService birim testleri — Redis-first reaction servisi test kapsamı
package com.founder.debateapp.unit.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.document.debate.ReactionType;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.exception.error.debate.DebateNotLiveException;
import com.founder.debateapp.exception.error.debate.DuplicateReactionException;
import com.founder.debateapp.exception.error.debate.NotParticipantException;
import com.founder.debateapp.exception.error.debate.ReactionNotFoundException;
import com.founder.debateapp.service.document.DebateDocumentHelper;
import com.founder.debateapp.service.redis.ReactionCacheService;
import com.founder.debateapp.service.sync.reaction.PendingReaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.ListOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReactionCacheServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private RedisProperties redisProperties;

    @Mock
    private DebateDocumentHelper helper;

    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private HashOperations<String, Object, Object> hashOps;

    @Mock
    private SetOperations<String, Object> setOps;

    @Mock
    private ListOperations<String, Object> listOps;

    @InjectMocks
    private ReactionCacheService service;

    private static final int DEBATE_ID = 1;
    private static final String ARG_ID = "arg-123";
    private static final int USER_ID = 42;

    @BeforeEach
    void setUp() {
        var cacheConfig = new RedisProperties.Cache();
        cacheConfig.setDebateTtlSeconds(7200L);
        when(redisProperties.getCache()).thenReturn(cacheConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(redisTemplate.opsForList()).thenReturn(listOps);
    }

    private UserEmbed buildUserEmbed() {
        return UserEmbed.builder()
                .userId(USER_ID)
                .firstName("Ali")
                .lastName("Veli")
                .userName("aliveli")
                .profilePictureId("pic-1")
                .build();
    }

    private ReactionRequest fireRequest() {
        return new ReactionRequest(ReactionType.FIRE);
    }

    @Test
    void addReaction_success_shouldIncrementCountSetUserAndPushPending() throws Exception {
        when(helper.resolveUserEmbed(USER_ID)).thenReturn(buildUserEmbed());
        when(hashOps.hasKey("debate:reaction:user:1:42", ARG_ID)).thenReturn(false);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"operation\":\"ADD\"}");

        var result = service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest());

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo("FIRE");
        assertThat(result.user().userId()).isEqualTo(USER_ID);
        assertThat(result.user().firstName()).isEqualTo("Ali");
        assertThat(result.createdAt()).isNotNull();

        verify(hashOps).increment("debate:reactions:1", "arg-123:FIRE", 1);
        verify(hashOps).put("debate:reaction:user:1:42", ARG_ID, "FIRE");
        verify(setOps).add("debate:reaction:users:1", "42");
        verify(listOps).rightPush(eq("debate:reactions:pending:1"), anyString());
        verify(redisTemplate).expire(eq("debate:reactions:1"), eq(Duration.ofSeconds(7200L)));
        verify(redisTemplate).expire(eq("debate:reaction:user:1:42"), eq(Duration.ofSeconds(7200L)));
        verify(redisTemplate).expire(eq("debate:reaction:users:1"), eq(Duration.ofSeconds(7200L)));
        verify(redisTemplate).expire(eq("debate:reactions:pending:1"), eq(Duration.ofSeconds(7200L)));
    }

    @Test
    void addReaction_duplicate_shouldThrowDuplicateReaction() {
        when(helper.resolveUserEmbed(USER_ID)).thenReturn(buildUserEmbed());
        when(hashOps.hasKey("debate:reaction:user:1:42", ARG_ID)).thenReturn(true);

        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest()))
                .isInstanceOf(DuplicateReactionException.class);

        verify(hashOps, never()).increment(anyString(), any(), anyLong());
    }

    @Test
    void addReaction_debateNotLive_shouldThrowDebateNotLive() {
        doThrow(new DebateNotLiveException()).when(helper).ensureLiveAccepted(DEBATE_ID, USER_ID);

        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest()))
                .isInstanceOf(DebateNotLiveException.class);

        verify(hashOps, never()).increment(anyString(), any(), anyLong());
    }

    @Test
    void addReaction_notParticipant_shouldThrowNotParticipant() {
        doThrow(new NotParticipantException()).when(helper).ensureLiveAccepted(DEBATE_ID, USER_ID);

        assertThatThrownBy(() -> service.addReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest()))
                .isInstanceOf(NotParticipantException.class);

        verify(hashOps, never()).increment(anyString(), any(), anyLong());
    }

    @Test
    void updateReaction_success_shouldDecrementOldIncrementNewAndPushPending() throws Exception {
        when(hashOps.get("debate:reaction:user:1:42", ARG_ID)).thenReturn("HEART");
        when(helper.resolveUserEmbed(USER_ID)).thenReturn(buildUserEmbed());
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"operation\":\"UPDATE\"}");

        var request = new ReactionRequest(ReactionType.FIRE);
        var result = service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, request);

        assertThat(result.argumentId()).isEqualTo(ARG_ID);
        assertThat(result.type()).isEqualTo("FIRE");
        assertThat(result.user().userId()).isEqualTo(USER_ID);

        verify(hashOps).increment("debate:reactions:1", "arg-123:HEART", -1);
        verify(hashOps).increment("debate:reactions:1", "arg-123:FIRE", 1);
        verify(hashOps).put("debate:reaction:user:1:42", ARG_ID, "FIRE");
        verify(listOps).rightPush(eq("debate:reactions:pending:1"), anyString());
    }

    @Test
    void updateReaction_notFound_shouldThrowReactionNotFound() {
        when(hashOps.get("debate:reaction:user:1:42", ARG_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.updateReaction(DEBATE_ID, ARG_ID, USER_ID, fireRequest()))
                .isInstanceOf(ReactionNotFoundException.class);

        verify(hashOps, never()).increment(anyString(), any(), anyLong());
    }

    @Test
    void deleteReaction_success_shouldDecrementCountAndRemoveUserHash() throws Exception {
        when(hashOps.get("debate:reaction:user:1:42", ARG_ID)).thenReturn("FIRE");
        when(hashOps.size("debate:reaction:user:1:42")).thenReturn(1L);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"operation\":\"DELETE\"}");

        service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID);

        verify(hashOps).increment("debate:reactions:1", "arg-123:FIRE", -1);
        verify(hashOps).delete("debate:reaction:user:1:42", ARG_ID);
        verify(listOps).rightPush(eq("debate:reactions:pending:1"), anyString());
    }

    @Test
    void deleteReaction_lastReaction_shouldDeleteUserHashAndRemoveFromUsersSet() throws Exception {
        when(hashOps.get("debate:reaction:user:1:42", ARG_ID)).thenReturn("FIRE");
        when(hashOps.size("debate:reaction:user:1:42")).thenReturn(0L);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"operation\":\"DELETE\"}");

        service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID);

        verify(hashOps).increment("debate:reactions:1", "arg-123:FIRE", -1);
        verify(hashOps).delete("debate:reaction:user:1:42", ARG_ID);
        verify(redisTemplate).delete("debate:reaction:user:1:42");
        verify(setOps).remove("debate:reaction:users:1", "42");
    }

    @Test
    void deleteReaction_notFound_shouldThrowReactionNotFound() {
        when(hashOps.get("debate:reaction:user:1:42", ARG_ID)).thenReturn(null);

        assertThatThrownBy(() -> service.deleteReaction(DEBATE_ID, ARG_ID, USER_ID))
                .isInstanceOf(ReactionNotFoundException.class);

        verify(hashOps, never()).increment(anyString(), any(), anyLong());
    }

    @Test
    void getGroupedCounts_withData_shouldParseAndFilter() {
        Map<Object, Object> raw = new LinkedHashMap<>();
        raw.put("arg1:LIKE", "5");
        raw.put("arg2:DISLIKE", "3");
        raw.put("arg1:HEART", "2");
        when(hashOps.entries("debate:reactions:1")).thenReturn(raw);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1"));

        assertThat(result).containsKey("arg1");
        assertThat(result).doesNotContainKey("arg2");
        assertThat(result.get("arg1"))
                .containsEntry("LIKE", 5)
                .containsEntry("HEART", 2);
    }

    @Test
    void getGroupedCounts_emptyRedis_shouldReturnEmptyMap() {
        when(hashOps.entries("debate:reactions:1")).thenReturn(Map.of());

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg1"));

        assertThat(result).isEmpty();
    }

    @Test
    void getGroupedCounts_onlyRequestedArgIdsFiltered() {
        Map<Object, Object> raw = new LinkedHashMap<>();
        raw.put("arg1:FIRE", "10");
        raw.put("arg3:CLAP", "7");
        raw.put("arg2:HEART", "4");
        when(hashOps.entries("debate:reactions:1")).thenReturn(raw);

        var result = service.getGroupedCounts(DEBATE_ID, List.of("arg2"));

        assertThat(result).containsOnlyKeys("arg2");
        assertThat(result.get("arg2")).containsEntry("HEART", 4);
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
    void deleteReactionKeys_shouldDeleteAllKeysAndUserHashes() {
        when(setOps.members("debate:reaction:users:1"))
                .thenReturn(Set.of((Object) "42", (Object) "99"));

        service.deleteReactionKeys(DEBATE_ID);

        verify(redisTemplate).delete("debate:reaction:user:1:42");
        verify(redisTemplate).delete("debate:reaction:user:1:99");
        verify(redisTemplate).delete("debate:reactions:1");
        verify(redisTemplate).delete("debate:reactions:pending:1");
        verify(redisTemplate).delete("debate:reaction:users:1");
    }
}
