package com.founder.debateservice.kafka.consumer.moderation;

import com.founder.debateservice.kafka.inbound.moderation.DebateContentRemovalRequestedEvent;
import com.founder.debateservice.service.moderation.DebateContentActionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "moderation.debate.events", groupId = "debate-moderation-content-sync", concurrency = "1")
public class ModerationEventConsumer {

    private final DebateContentActionService contentActionService;

    @KafkaHandler
    public void handle(DebateContentRemovalRequestedEvent event) {
        contentActionService.apply(event);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("Ignored unknown moderation event: {}", event.getClass().getSimpleName());
    }
}
