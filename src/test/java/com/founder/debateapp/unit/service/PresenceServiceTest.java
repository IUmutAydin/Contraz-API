package com.founder.debateapp.unit.service;

import com.founder.debateapp.config.RedisProperties;
import com.founder.debateapp.service.redis.PresenceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PresenceServiceTest {

    @Mock private RedisTemplate<String, Object> redisTemplate;
    @Mock private RedisProperties redisProperties;
    @Mock private RedisProperties.Presence presenceProperties;
    @Mock private HashOperations<String, Object, Object> hashOps;
    @Mock private SetOperations<String, Object> setOps;

    @InjectMocks private PresenceService presenceService;

    @Test
    void heartbeat_shouldSetOnlineAndAddToOnlineSet() {
        when(redisProperties.getPresence()).thenReturn(presenceProperties);
        when(presenceProperties.getUserTtlSeconds()).thenReturn(60L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        presenceService.heartbeat(1, 5);

        verify(hashOps).put("presence:user:1", "status", "ONLINE");
        verify(hashOps).put(eq("presence:user:1"), eq("lastSeen"), anyString());
        verify(hashOps).put("presence:user:1", "currentDebate", "5");
        verify(redisTemplate).expire("presence:user:1", Duration.ofSeconds(60));
        verify(setOps).add("presence:online", "1");
    }

    @Test
    void heartbeat_withoutDebate_shouldSetEmptyDebate() {
        when(redisProperties.getPresence()).thenReturn(presenceProperties);
        when(presenceProperties.getUserTtlSeconds()).thenReturn(60L);
        when(redisTemplate.opsForHash()).thenReturn(hashOps);
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        presenceService.heartbeat(1, null);

        verify(hashOps).put("presence:user:1", "currentDebate", "");
    }

    @Test
    void goOffline_shouldDeleteUserKeyAndRemoveFromOnlineSet() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);

        presenceService.goOffline(1);

        verify(redisTemplate).delete("presence:user:1");
        verify(setOps).remove("presence:online", "1");
    }

    @Test
    void isOnline_shouldReturnTrue() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(setOps.isMember("presence:online", "1")).thenReturn(true);

        assertThat(presenceService.isOnline(1)).isTrue();
    }

    @Test
    void isOnline_shouldReturnFalse() {
        when(redisTemplate.opsForSet()).thenReturn(setOps);
        when(setOps.isMember("presence:online", "1")).thenReturn(false);

        assertThat(presenceService.isOnline(1)).isFalse();
    }
}
