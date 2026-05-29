package com.founder.gateway.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.List;

import static com.founder.gateway.ratelimit.RateLimitProperties.RouteLimit;

@Service
@RequiredArgsConstructor
public class RateLimitService {

    private final ReactiveStringRedisTemplate redisTemplate;
    private final RateLimitProperties properties;
    private final RedisScript<Long> rateLimitScript;

    public Mono<Boolean> isAllowed(String routeName, String key) {
        RouteLimit routeLimit = properties.getRoutes().get(routeName);
        if (routeLimit == null) {
            return Mono.just(true);
        }

        String redisKey = properties.getKeyPrefix() + key + ":" + routeName;

        return redisTemplate.execute(rateLimitScript,
                        List.of(redisKey),
                        String.valueOf(routeLimit.getRefillSeconds()))
                .next()
                .map(count -> count <= routeLimit.getCapacity());
    }
}
