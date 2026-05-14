package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.service.redis.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PresenceServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private RedisProperties redisProperties;

    @Mock
    private HashOperations<String, Object, Object> hashOps;

    @Mock
    private SetOperations<String, Object> setOps;

    @InjectMocks
    private PresenceService service;

    @BeforeEach
    void setUp() {
        var presenceConfig = new RedisProperties.Presence();
        presenceConfig.setUserTtlSeconds(60L);
        when(redisProperties.getPresence()).thenReturn(presenceConfig);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);
    }

    @Test
    void heartbeat_withDebateId_shouldSetHashFieldsAddToOnlineSetAndExpire() {
        service.heartbeat(1, 42);

        verify(hashOps).put(eq("presence:user:1"), eq("status"), eq("ONLINE"));
        verify(hashOps).put(eq("presence:user:1"), eq("lastSeen"), any());
        verify(hashOps).put(eq("presence:user:1"), eq("currentDebate"), eq("42"));
        verify(setOps).add("presence:online", "1");
        verify(redisTemplate).expire(eq("presence:user:1"), eq(Duration.ofSeconds(60L)));
    }

    @Test
    void heartbeat_nullDebateId_shouldSetCurrentDebateToEmptyString() {
        service.heartbeat(1, null);

        verify(hashOps).put(eq("presence:user:1"), eq("status"), eq("ONLINE"));
        verify(hashOps).put(eq("presence:user:1"), eq("lastSeen"), any());
        verify(hashOps).put(eq("presence:user:1"), eq("currentDebate"), eq(""));
        verify(setOps).add("presence:online", "1");
    }

    @Test
    void getOnlineUserIds_withMembers_shouldReturnSet() {
        var expected = Set.of((Object) "1", (Object) "2", (Object) "3");
        when(setOps.members("presence:online")).thenReturn(expected);

        var result = service.getOnlineUserIds();

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void getOnlineUserIds_emptySet_shouldReturnEmpty() {
        var expected = Set.of();
        when(setOps.members("presence:online")).thenReturn(expected);

        var result = service.getOnlineUserIds();

        assertThat(result).isEmpty();
    }

    @Test
    void cleanupStaleEntries_someStale_shouldRemoveOnlyStaleEntries() {
        when(setOps.members("presence:online")).thenReturn(Set.of((Object) "1", (Object) "2", (Object) "3"));
        when(redisTemplate.hasKey("presence:user:1")).thenReturn(true);
        when(redisTemplate.hasKey("presence:user:2")).thenReturn(false);
        when(redisTemplate.hasKey("presence:user:3")).thenReturn(true);

        service.cleanupStaleEntries();

        verify(setOps).remove("presence:online", "2");
        verify(setOps, never()).remove(eq("presence:online"), eq("1"));
        verify(setOps, never()).remove(eq("presence:online"), eq("3"));
    }

    @Test
    void cleanupStaleEntries_allActive_shouldRemoveNone() {
        when(setOps.members("presence:online")).thenReturn(Set.of((Object) "1", (Object) "2"));
        when(redisTemplate.hasKey("presence:user:1")).thenReturn(true);
        when(redisTemplate.hasKey("presence:user:2")).thenReturn(true);

        service.cleanupStaleEntries();

        verify(setOps, never()).remove(anyString(), any());
    }

    @Test
    void cleanupStaleEntries_noOnlineUsers_shouldDoNothing() {
        when(setOps.members("presence:online")).thenReturn(null);

        service.cleanupStaleEntries();

        verify(redisTemplate, never()).hasKey(anyString());
        verify(setOps, never()).remove(anyString(), any());
    }
}
