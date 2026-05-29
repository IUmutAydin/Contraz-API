package com.founder.gateway.unit.ratelimit;

import com.founder.gateway.ratelimit.RateLimitProperties;
import com.founder.gateway.ratelimit.RateLimitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Map;

import static com.founder.gateway.ratelimit.RateLimitProperties.RouteLimit;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RateLimitServiceTest {

    @Mock
    private ReactiveStringRedisTemplate redisTemplate;

    @Mock
    private RateLimitProperties properties;

    @Mock
    private RedisScript<Long> rateLimitScript;

    @InjectMocks
    private RateLimitService rateLimitService;

    private RouteLimit routeLimit;

    @BeforeEach
    void setUp() {
        routeLimit = new RouteLimit();
        routeLimit.setCapacity(3);
        routeLimit.setRefillSeconds(60);
    }

    @Test
    void isAllowed_routeNotFound_shouldReturnTrue() {
        when(properties.getRoutes()).thenReturn(Map.of("debate", routeLimit));

        var result = rateLimitService.isAllowed("unknown-route", "42");

        StepVerifier.create(result)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void isAllowed_withinCapacity_shouldReturnTrue() {
        when(properties.getRoutes()).thenReturn(Map.of("debate", routeLimit));
        when(properties.getKeyPrefix()).thenReturn("ratelimit:");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(Flux.just(1L));

        var result = rateLimitService.isAllowed("debate", "42");

        StepVerifier.create(result)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void isAllowed_exactlyAtCapacity_shouldReturnTrue() {
        when(properties.getRoutes()).thenReturn(Map.of("debate", routeLimit));
        when(properties.getKeyPrefix()).thenReturn("ratelimit:");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(Flux.just(3L));

        var result = rateLimitService.isAllowed("debate", "42");

        StepVerifier.create(result)
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void isAllowed_exceedsCapacity_shouldReturnFalse() {
        when(properties.getRoutes()).thenReturn(Map.of("debate", routeLimit));
        when(properties.getKeyPrefix()).thenReturn("ratelimit:");
        when(redisTemplate.execute(any(RedisScript.class), anyList(), anyString()))
                .thenReturn(Flux.just(4L));

        var result = rateLimitService.isAllowed("debate", "42");

        StepVerifier.create(result)
                .expectNext(false)
                .verifyComplete();
    }
}
