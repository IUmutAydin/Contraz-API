package com.founder.debateservice.unit.service;

import com.founder.debateservice.config.RedisProperties;
import com.founder.debateservice.service.redis.PresenceTimerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Duration;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PresenceTimerServiceTest {

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @Mock
    private RedisProperties redisProperties;

    @InjectMocks
    private PresenceTimerService service;

    @BeforeEach
    void setUp() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    }

    @Test
    void startParticipantGrace_shouldRefreshLeaseWithConfiguredDuration() {
        when(redisProperties.getParticipantGraceSeconds()).thenReturn(300L);

        service.startParticipantGrace(42, 17);

        verify(valueOperations).set(
                PresenceTimerService.participantGraceKey(42, 17),
                "participant-grace",
                Duration.ofSeconds(300));
    }

    @Test
    void startDebateDepletion_shouldRefreshLeaseWithConfiguredDuration() {
        when(redisProperties.getDebateDepletionGraceSeconds()).thenReturn(300L);

        service.startDebateDepletion(42);

        verify(valueOperations).set(
                PresenceTimerService.debateDepletionKey(42),
                "debate-depletion",
                Duration.ofSeconds(300));
    }
}
