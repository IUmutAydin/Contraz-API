package com.founder.debateapp.service.sync.listener;

import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserSyncListener {

    private final MongoUserProfileRepository userProfileRepository;
    private final OutboxEventRepository outboxRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @org.springframework.scheduling.annotation.Async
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
            markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserCreatedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @org.springframework.scheduling.annotation.Async
    public void handleUserUpdated(UserUpdatedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc == null) {
                log.warn("UserProfileDocument not found for userId={}, skipping update", event.userId());
                markProcessed(String.valueOf(event.userId()), AggregateType.USER);
                return;
            }
            doc.setFirstName(event.firstName());
            doc.setLastName(event.lastName());
            doc.setUserName(event.userName());
            doc.setEmail(event.email());
            doc.setEnabled(event.enabled());
            userProfileRepository.save(doc);
            markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserUpdatedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @org.springframework.scheduling.annotation.Async
    public void handleUserSoftDeleted(UserSoftDeletedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc == null) {
                log.warn("UserProfileDocument not found for userId={}, skipping soft delete", event.userId());
                markProcessed(String.valueOf(event.userId()), AggregateType.USER);
                return;
            }
            doc.setEnabled(false);
            userProfileRepository.save(doc);
            markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserSoftDeletedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @org.springframework.scheduling.annotation.Async
    public void handleUserDeleted(UserDeletedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc != null) {
                userProfileRepository.delete(doc);
            } else {
                log.warn("UserProfileDocument not found for userId={}, skipping delete", event.userId());
            }
            markProcessed(String.valueOf(event.userId()), AggregateType.USER);
        } catch (Exception e) {
            log.error("Failed to sync UserDeletedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @org.springframework.scheduling.annotation.Async
    public void handleProfileCreated(ProfileCreatedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc != null) {
                doc.setBio(event.bio());
                doc.setEducation(event.education());
                doc.setProfilePictureUrl(event.profilePictureUrl());
                doc.setLocation(event.location());
                userProfileRepository.save(doc);
            }
            markProcessed(String.valueOf(event.userId()), AggregateType.PROFILE);
        } catch (Exception e) {
            log.error("Failed to sync ProfileCreatedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @org.springframework.scheduling.annotation.Async
    public void handleProfileUpdated(ProfileUpdatedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc == null) {
                log.warn("UserProfileDocument not found for userId={}, skipping profile update", event.userId());
                markProcessed(String.valueOf(event.userId()), AggregateType.PROFILE);
                return;
            }
            doc.setBio(event.bio());
            doc.setEducation(event.education());
            doc.setProfilePictureUrl(event.profilePictureUrl());
            doc.setLocation(event.location());
            userProfileRepository.save(doc);
            markProcessed(String.valueOf(event.userId()), AggregateType.PROFILE);
        } catch (Exception e) {
            log.error("Failed to sync ProfileUpdatedEvent for userId={}", event.userId(), e);
        }
    }

    private void markProcessed(String aggregateId, AggregateType aggregateType) {
        outboxRepository.findTopByAggregateTypeAndAggregateIdAndProcessedFalse(
                aggregateType, aggregateId
        ).ifPresent(outbox -> {
            outbox.setProcessed(true);
            outbox.setProcessedAt(Instant.now());
            outboxRepository.save(outbox);
        });
    }
}
