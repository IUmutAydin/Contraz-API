package com.founder.userservice.kafka;

import com.founder.userservice.kafka.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventProducer {

    private static final String TOPIC = "user.events";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleUserCreated(UserCreatedEvent event) {
        kafkaTemplate.send(TOPIC, event.userId().toString(), event);
        log.info("Published UserCreatedEvent for userId={}", event.userId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleUserUpdated(UserUpdatedEvent event) {
        kafkaTemplate.send(TOPIC, event.userId().toString(), event);
        log.info("Published UserUpdatedEvent for userId={}", event.userId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleProfileUpdated(ProfileUpdatedEvent event) {
        kafkaTemplate.send(TOPIC, event.userId().toString(), event);
        log.info("Published ProfileUpdatedEvent for userId={}", event.userId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleUserSoftDeleted(UserSoftDeletedEvent event) {
        kafkaTemplate.send(TOPIC, event.userId().toString(), event);
        log.info("Published UserSoftDeletedEvent for userId={}", event.userId());
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleUserDeleted(UserDeletedEvent event) {
        kafkaTemplate.send(TOPIC, event.userId().toString(), event);
        log.info("Published UserDeletedEvent for userId={}", event.userId());
    }
}
