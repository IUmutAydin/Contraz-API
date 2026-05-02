package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
@RequiredArgsConstructor
@Slf4j
public class MongoUserListener {

    private final MongoUserProfileRepository userProfileRepository;
    private final OutboxHelper outboxHelper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserCreated(UserCreatedEvent event) {
        try {
            userProfileRepository.save(UserProfileDocument.builder()
                    .userId(event.userId())
                    .firstName(event.firstName())
                    .lastName(event.lastName())
                    .userName(event.userName())
                    .email(event.email())
                    .enabled(event.enabled())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserCreatedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserUpdated(UserUpdatedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc == null) {
                log.warn("UserProfileDocument not found for userId={}, skipping update", event.userId());
                outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.USER);
                return;
            }
            doc.setFirstName(event.firstName());
            doc.setLastName(event.lastName());
            doc.setUserName(event.userName());
            doc.setEmail(event.email());
            doc.setEnabled(event.enabled());
            userProfileRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserUpdatedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserSoftDeleted(UserSoftDeletedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc == null) {
                log.warn("UserProfileDocument not found for userId={}, skipping soft delete", event.userId());
                outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.USER);
                return;
            }
            doc.setEnabled(false);
            userProfileRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserSoftDeletedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleUserDeleted(UserDeletedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc != null) {
                userProfileRepository.delete(doc);
            } else {
                log.warn("UserProfileDocument not found for userId={}, skipping delete", event.userId());
            }
            outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserDeletedEvent for userId={}", event.userId(), e);
        }
    }
}
