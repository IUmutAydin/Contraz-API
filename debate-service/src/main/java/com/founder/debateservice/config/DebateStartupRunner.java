package com.founder.debateservice.config;

import com.founder.debateservice.service.redis.DebateLiveCacheService;
import com.founder.debateservice.service.redis.PresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DebateStartupRunner {

    private static final String DEPLETE_KEY_PREFIX = "debate:deplete:";
    private static final long DEPLETE_TTL_SECONDS = 300;

    private final DebateLiveCacheService liveCacheService;
    private final PresenceService presenceService;
    private final RedisTemplate<String, Object> redisTemplate;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        try {
            log.info("Running startup safety check for LIVE debates");
            presenceService.clearAllPresence();

            List<Integer> liveDebateIds = liveCacheService.getAllCachedLiveDebateIds();
            for (Integer debateId : liveDebateIds) {
                Boolean exists = redisTemplate.hasKey(DEPLETE_KEY_PREFIX + debateId);
                if (exists != null && exists) continue;
                redisTemplate.opsForValue().set(DEPLETE_KEY_PREFIX + debateId,
                        String.valueOf(System.currentTimeMillis()),
                        Duration.ofSeconds(DEPLETE_TTL_SECONDS));
                log.info("Startup: deplete timer set for debateId={}", debateId);
            }
        } catch (Exception e) {
            log.warn("Startup safety check skipped: {}", e.getMessage());
        }
    }
}
