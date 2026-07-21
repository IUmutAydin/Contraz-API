package com.founder.debateapp.websocket.handler;

import com.founder.debateapp.service.redis.DebateParticipantCacheService;
import com.founder.debateapp.service.redis.PresenceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.time.Duration;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketDisconnectHandler {

    private static final String DEPLETE_KEY_PREFIX = "debate:deplete:";
    private static final long DEPLETE_TTL_SECONDS = 300;

    private final PresenceService presenceService;
    private final DebateParticipantCacheService participantCacheService;
    private final RedisTemplate<String, Object> redisTemplate;

    @EventListener
    public void handleDisconnect(SessionDisconnectEvent event) {
        if (event.getUser() == null) {
            log.debug("Disconnect handler skipped: no principal for session {}", event.getSessionId());
            return;
        }

        Integer userId;
        try {
            userId = Integer.valueOf(event.getUser().getName());
        } catch (NumberFormatException e) {
            log.debug("Disconnect handler skipped: invalid userId in principal name={}", event.getUser().getName());
            return;
        }

        Integer currentDebate = presenceService.getCurrentDebate(userId);
        presenceService.setOffline(userId);

        if (currentDebate == null) {
            log.debug("Disconnect handler skipped: no currentDebate for userId={}", userId);
            return;
        }

        var participant = participantCacheService.findCachedParticipant(currentDebate, userId);
        if (participant == null) {
            log.debug("Disconnect handler skipped: participant cache miss for debateId={}, userId={}", currentDebate, userId);
            return;
        }

        String role = participant.getRole();
        if (!"CREATOR".equals(role) && !"MODERATOR".equals(role)) {
            log.debug("Disconnect handler skipped: role {} not creator/moderator for userId={}", role, userId);
            return;
        }

        List<Integer> onlineMods = presenceService.getOnlineCreatorOrModeratorIds(currentDebate);
        if (!onlineMods.isEmpty()) {
            log.debug("Disconnect handler skipped: online mods still present for debateId={}, count={}", currentDebate, onlineMods.size());
            return;
        }

        String key = DEPLETE_KEY_PREFIX + currentDebate;
        redisTemplate.opsForValue().set(key, String.valueOf(System.currentTimeMillis()),
                Duration.ofSeconds(DEPLETE_TTL_SECONDS));
        log.info("Deplete timer started for debateId={}, last mod/creator userId={} disconnected", currentDebate, userId);
    }
}
