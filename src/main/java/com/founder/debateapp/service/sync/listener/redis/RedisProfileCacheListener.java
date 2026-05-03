package com.founder.debateapp.service.sync.listener.redis;

import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.sync.event.ProfileUpdatedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@RequiredArgsConstructor
@Slf4j
public class RedisProfileCacheListener {

    private final UserProfileCacheService userProfileCacheService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleProfileUpdated(ProfileUpdatedEvent event) {
        try {
            userProfileCacheService.invalidateProfile(event.userId());
            log.debug("Invalidated profile cache for userId={}", event.userId());
        } catch (Exception e) {
            log.error("Failed to invalidate profile cache for userId={}", event.userId(), e);
        }
    }
}
