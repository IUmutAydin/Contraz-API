package com.founder.debateservice.listener;

import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.service.redis.PresenceTimerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.KeyExpirationEventMessageListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class ParticipantGraceExpirationListener extends KeyExpirationEventMessageListener {

    private final ParticipantService participantService;
    private final PresenceService presenceService;

    public ParticipantGraceExpirationListener(RedisMessageListenerContainer container,
                                              ParticipantService participantService,
                                              PresenceService presenceService) {
        super(container);
        this.participantService = participantService;
        this.presenceService = presenceService;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = message.toString();
        if (expiredKey == null || !expiredKey.startsWith(PresenceTimerService.PARTICIPANT_GRACE_KEY_PREFIX)) {
            return;
        }

        var ids = expiredKey.substring(PresenceTimerService.PARTICIPANT_GRACE_KEY_PREFIX.length()).split(":", -1);
        if (ids.length != 2) return;

        Integer debateId;
        Integer userId;
        try {
            debateId = Integer.valueOf(ids[0]);
            userId = Integer.valueOf(ids[1]);
        } catch (NumberFormatException e) {
            return;
        }

        if (presenceService.isOnline(userId, debateId)) {
            log.info("Participant grace expired but user is online again, debateId={}, userId={}", debateId, userId);
            return;
        }

        log.info("Participant grace expired, leaving debateId={}, userId={}", debateId, userId);
        participantService.leave(debateId, userId);
    }
}
