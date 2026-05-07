package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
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
public class MongoDebateSessionListener {

    private final DebateSessionMongoRepository sessionRepository;
    private final MongoUserProfileRepository userProfileRepository;
    private final OutboxHelper outboxHelper;
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCreated(DebateCreatedEvent event) {
        syncErrorHandler.handle("DebateCreatedEvent for debateId=" + event.debateId(), () -> {
            var creator = buildCreatorEmbed(event.creatorId());
            sessionRepository.save(DebateSessionDocument.builder()
                    .debateId(event.debateId())
                    .title(event.title())
                    .slug(event.slug())
                    .description(event.description())
                    .topic(event.topic())
                    .tags(event.tags() != null ? event.tags() : java.util.List.of())
                    .creator(creator)
                    .status(event.status())
                    .format(event.format())
                    .visibility(event.visibility())
                    .language(event.language())
                    .maxParticipants(event.maxParticipants())
                    .minUpvotesToWin(event.minUpvotesToWin())
                    .scheduledAt(event.scheduledAt())
                    .durationMinutes(event.durationMinutes())
                    .coverImageUrl(event.coverImageUrl())
                    .rules(event.rules())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        syncErrorHandler.handle("DebateUpdatedEvent for debateId=" + event.debateId(), () -> {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            if (event.title() != null) doc.setTitle(event.title());
            if (event.slug() != null) doc.setSlug(event.slug());
            if (event.description() != null) doc.setDescription(event.description());
            if (event.topic() != null) doc.setTopic(event.topic());
            if (event.status() != null) doc.setStatus(event.status());
            if (event.format() != null) doc.setFormat(event.format());
            if (event.visibility() != null) doc.setVisibility(event.visibility());
            if (event.language() != null) doc.setLanguage(event.language());
            if (event.maxParticipants() != null) doc.setMaxParticipants(event.maxParticipants());
            if (event.minUpvotesToWin() != null) doc.setMinUpvotesToWin(event.minUpvotesToWin());
            if (event.scheduledAt() != null) doc.setScheduledAt(event.scheduledAt());
            if (event.durationMinutes() != null) doc.setDurationMinutes(event.durationMinutes());
            if (event.coverImageUrl() != null) doc.setCoverImageUrl(event.coverImageUrl());
            if (event.rules() != null) doc.setRules(event.rules());
            if (event.tags() != null) doc.setTags(event.tags());
            doc.setDeleted(event.deleted());
            sessionRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        syncErrorHandler.handle("DebateStartedEvent for debateId=" + event.debateId(), () -> {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setStatus(event.status());
            doc.setStartedAt(event.startedAt());
            sessionRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        syncErrorHandler.handle("DebateCompletedEvent for debateId=" + event.debateId(), () -> {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setStatus(event.status());
            doc.setEndedAt(event.endedAt());
            sessionRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        syncErrorHandler.handle("DebateCancelledEvent for debateId=" + event.debateId(), () -> {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setStatus(event.status());
            sessionRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateDeleted(DebateDeletedEvent event) {
        syncErrorHandler.handle("DebateDeletedEvent for debateId=" + event.debateId(), () -> {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setDeleted(true);
            sessionRepository.save(doc);
            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    private UserEmbed buildCreatorEmbed(Integer creatorId) {
        var profile = userProfileRepository.findByUserId(creatorId).orElse(null);
        if (profile != null) {
            return UserEmbed.builder()
                    .userId(creatorId)
                    .firstName(profile.getFirstName())
                    .lastName(profile.getLastName())
                    .userName(profile.getUserName())
                    .build();
        }
        return UserEmbed.builder().userId(creatorId).build();
    }
}
