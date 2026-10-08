package com.founder.debateservice.unit.config;

import com.founder.debateservice.config.DebateStartupRunner;
import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.PresenceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;
import java.util.List;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DebateStartupRunnerTest {

    @Mock
    private DebateLiveCacheService liveCacheService;

    @Mock
    private PresenceService presenceService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOps;

    @InjectMocks
    private DebateStartupRunner runner;

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    @Test
    void onStartup_shouldClearAllPresence() {
        when(liveCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of());

        runner.onStartup();

        verify(presenceService).clearAllPresence();
    }

    @Test
    void onStartup_noLiveDebates_shouldDoNothingElse() {
        when(liveCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of());

        runner.onStartup();

        verify(presenceService).clearAllPresence();
        verify(valueOps, never()).set(ArgumentMatchers.anyString(),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void onStartup_liveDebatesWithoutExistingKey_shouldSetDepleteKeys() {
        when(liveCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1, 2));
        when(redisTemplate.hasKey("debate:deplete:1")).thenReturn(false);
        when(redisTemplate.hasKey("debate:deplete:2")).thenReturn(false);

        runner.onStartup();

        verify(presenceService).clearAllPresence();
        verify(valueOps).set(ArgumentMatchers.eq("debate:deplete:1"),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(Duration.ofSeconds(300)));
        verify(valueOps).set(ArgumentMatchers.eq("debate:deplete:2"),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(Duration.ofSeconds(300)));
    }

    @Test
    void onStartup_liveDebatesWithExistingKey_shouldSkip() {
        when(liveCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1));
        when(redisTemplate.hasKey("debate:deplete:1")).thenReturn(true);

        runner.onStartup();

        verify(presenceService).clearAllPresence();
        verify(valueOps, never()).set(ArgumentMatchers.eq("debate:deplete:1"),
                ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void onStartup_mixedDebates_shouldSetOnlyMissingKeys() {
        when(liveCacheService.getAllCachedLiveDebateIds()).thenReturn(List.of(1, 2, 3));
        when(redisTemplate.hasKey("debate:deplete:1")).thenReturn(false);
        when(redisTemplate.hasKey("debate:deplete:2")).thenReturn(true);
        when(redisTemplate.hasKey("debate:deplete:3")).thenReturn(false);

        runner.onStartup();

        verify(presenceService).clearAllPresence();
        verify(valueOps).set(ArgumentMatchers.eq("debate:deplete:1"),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(Duration.ofSeconds(300)));
        verify(valueOps, never()).set(ArgumentMatchers.eq("debate:deplete:2"),
                ArgumentMatchers.any(), ArgumentMatchers.any());
        verify(valueOps).set(ArgumentMatchers.eq("debate:deplete:3"),
                ArgumentMatchers.anyString(),
                ArgumentMatchers.eq(Duration.ofSeconds(300)));
    }
}
