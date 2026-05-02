package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.sync.event.ProfileCreatedEvent;
import com.founder.debateapp.service.sync.event.ProfileUpdatedEvent;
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
public class MongoProfileListener {

    private final MongoUserProfileRepository userProfileRepository;
    private final OutboxHelper outboxHelper;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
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
            outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.PROFILE);
        } catch (Exception e) {
            log.error("Failed to sync ProfileCreatedEvent for userId={}", event.userId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleProfileUpdated(ProfileUpdatedEvent event) {
        try {
            var doc = userProfileRepository.findByUserId(event.userId());
            if (doc == null) {
                log.warn("UserProfileDocument not found for userId={}, skipping profile update", event.userId());
                outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.PROFILE);
                return;
            }
            doc.setBio(event.bio());
            doc.setEducation(event.education());
            doc.setProfilePictureUrl(event.profilePictureUrl());
            doc.setLocation(event.location());
            userProfileRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.userId()), AggregateType.PROFILE);
        } catch (Exception e) {
            log.error("Failed to sync ProfileUpdatedEvent for userId={}", event.userId(), e);
        }
    }
}
