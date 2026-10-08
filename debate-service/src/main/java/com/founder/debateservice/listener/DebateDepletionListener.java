package com.founder.debateservice.listener;

import com.founder.debateservice.service.core.debate.DebateService;
import com.founder.debateservice.service.redis.PresenceService;
import com.founder.debateservice.service.redis.PresenceTimerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.listener.KeyExpirationEventMessageListener;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;

import java.util.List;

@Slf4j
@Component
public class DebateDepletionListener extends KeyExpirationEventMessageListener {

    private final DebateService debateService;
    private final PresenceService presenceService;

    public DebateDepletionListener(RedisMessageListenerContainer container,
                                    DebateService debateService,
                                    PresenceService presenceService) {
        super(container);
        this.debateService = debateService;
        this.presenceService = presenceService;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = message.toString();
        if (expiredKey == null || !expiredKey.startsWith(PresenceTimerService.DEBATE_DEPLETE_KEY_PREFIX)) return;

        Integer debateId;
        try {
            debateId = Integer.valueOf(expiredKey.substring(PresenceTimerService.DEBATE_DEPLETE_KEY_PREFIX.length()));
        } catch (NumberFormatException e) {
            return;
        }

        List<Integer> onlineMods = presenceService.getOnlineCreatorOrModeratorIds(debateId);
        if (!onlineMods.isEmpty()) {
            log.info("Deplete cancelled for debateId={}, online mods found: {}", debateId, onlineMods);
            return;
        }

        log.info("Depleting debateId={}, no online moderators/creators after grace period", debateId);
        debateService.deplete(debateId);
    }
}
