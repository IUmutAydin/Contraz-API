package com.founder.debateservice.kafka.consumer.reaction;

import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.service.sync.reaction.ReactionSyncProcessor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-reaction-sync", concurrency = "1")
public class ReactionFlushConsumer {

    private final ReactionSyncProcessor reactionSyncProcessor;

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event) {
        reactionSyncProcessor.finalFlush(event.debateId());
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event) {
        reactionSyncProcessor.finalFlush(event.debateId());
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event) {
        reactionSyncProcessor.finalFlush(event.debateId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
    }
}
