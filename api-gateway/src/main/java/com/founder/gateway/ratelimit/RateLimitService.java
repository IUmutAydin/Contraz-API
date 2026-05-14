package com.founder.gateway.ratelimit;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.util.List;

import static com.founder.gateway.ratelimit.RateLimitProperties.RouteLimit;

@Service
@RequiredArgsConstructor
public class RateLimitService {

    private static final String INCREMENT_AND_EXPIRE_SCRIPT = """
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
                redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return count
            """;

    private final ReactiveStringRedisTemplate redisTemplate;
    private final RateLimitProperties properties;

    public Mono<Boolean> isAllowed(String routeName, String key) {
        RouteLimit routeLimit = properties.getRoutes().get(routeName);
        if (routeLimit == null) {
            return Mono.just(true);
        }

        String redisKey = properties.getKeyPrefix() + key + ":" + routeName;
        DefaultRedisScript<Long> script = new DefaultRedisScript<>(INCREMENT_AND_EXPIRE_SCRIPT, Long.class);

        return redisTemplate.execute(script,
                        List.of(redisKey),
                        String.valueOf(routeLimit.getRefillSeconds()))
                .next()
                .map(count -> count <= routeLimit.getCapacity());
    }
}
