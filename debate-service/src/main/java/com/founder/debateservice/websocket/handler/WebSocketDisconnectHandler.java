package com.founder.debateservice.websocket.handler;

import com.founder.debateservice.service.redis.DebateParticipantCacheService;
import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.service.redis.PresenceTimerService;
import com.founder.debateservice.service.core.DebateServiceHelper;
import com.founder.debateservice.service.core.participant.ParticipantService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketDisconnectHandler {

    private final PresenceService presenceService;
    private final DebateParticipantCacheService participantCacheService;
    private final ParticipantService participantService;
    private final PresenceTimerService presenceTimerService;
    private final DebateServiceHelper debateServiceHelper;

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

        var offlinePresence = presenceService.setOffline(userId, event.getSessionId());
        if (offlinePresence.isEmpty()) {
            log.debug("Disconnect handler skipped: session is not the current presence session for userId={}", userId);
            return;
        }

        Integer currentDebate = offlinePresence.get().getCurrentDebate();

        if (currentDebate == null) {
            log.debug("Disconnect handler skipped: no currentDebate for userId={}", userId);
            return;
        }

        if (!debateServiceHelper.isLive(currentDebate)) {
            log.debug("Disconnect handler skipped: debate is no longer live for debateId={}, userId={}",
                    currentDebate, userId);
            return;
        }

        var cachedParticipant = participantCacheService.findCachedParticipant(currentDebate, userId);
        String role;
        String status;
        if (cachedParticipant != null) {
            role = cachedParticipant.getRole();
            status = cachedParticipant.getStatus();
        } else {
            var databaseParticipant = participantService.findCurrentParticipant(currentDebate, userId);
            if (databaseParticipant.isEmpty()) {
                log.debug("Disconnect handler skipped: participant not found for debateId={}, userId={}", currentDebate, userId);
                return;
            }
            role = databaseParticipant.get().role().name();
            status = databaseParticipant.get().status().name();
            log.debug("Participant cache miss resolved from PostgreSQL for debateId={}, userId={}", currentDebate, userId);
        }

        if (!"ACCEPTED".equals(status)) {
            log.debug("Disconnect handler skipped: participant status {} is not accepted for userId={}",
                    status, userId);
            return;
        }
        presenceTimerService.startParticipantGrace(currentDebate, userId);
        if (!"CREATOR".equals(role) && !"MODERATOR".equals(role)) {
            log.debug("Participant grace timer started for debateId={}, userId={}", currentDebate, userId);
            return;
        }

        List<Integer> onlineMods = presenceService.getOnlineCreatorOrModeratorIds(currentDebate);
        if (!onlineMods.isEmpty()) {
            log.debug("Disconnect handler skipped: online mods still present for debateId={}, count={}", currentDebate, onlineMods.size());
            return;
        }

        presenceTimerService.startDebateDepletion(currentDebate);
        log.info("Deplete timer started for debateId={}, no online creator/moderator after userId={} disconnected",
                currentDebate, userId);
    }
}
