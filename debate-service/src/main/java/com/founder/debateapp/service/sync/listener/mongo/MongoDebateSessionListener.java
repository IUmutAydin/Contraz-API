package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.mapper.EventMapper;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.event.sync.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.function.Consumer;

@Service
@RequiredArgsConstructor
@Slf4j
public class MongoDebateSessionListener {

    private final DebateSessionMongoRepository sessionRepository;
    private final MongoUserProfileRepository userProfileRepository;
    private final ParticipantDocumentService participantDocumentService;
    private final DocumentMapper documentMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCreated(DebateCreatedEvent event) {
        syncErrorHandler.handle("DebateCreatedEvent for debateId=" + event.debateId(), () -> {
            var creator = resolveUserEmbed(event.creatorId());
            sessionRepository.save(eventMapper.toDebateSessionDocument(event, creator));

            var creatorItem = ParticipantItem.builder()
                    .participantId(null)
                    .user(creator)
                    .side(ParticipantSide.OBSERVER.name())
                    .role(ParticipantRole.CREATOR.name())
                    .status(ParticipantStatus.ACCEPTED.name())
                    .build();
            participantDocumentService.addParticipant(event.debateId(), creatorItem);

            outboxHelper.markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        syncErrorHandler.handle("DebateUpdatedEvent for debateId=" + event.debateId(), () -> {
            withSession(event.debateId(), doc -> {
                if (event.title() != null) doc.setTitle(event.title());
                if (event.slug() != null) doc.setSlug(event.slug());
                if (event.description() != null) doc.setDescription(event.description());
                if (event.topic() != null) doc.setTopic(event.topic());
                if (event.status() != null) doc.setStatus(event.status());
                if (event.format() != null) doc.setFormat(event.format());
                if (event.visibility() != null) doc.setVisibility(event.visibility());
                if (event.language() != null) doc.setLanguage(event.language());
                if (event.maxParticipants() != null) doc.setMaxParticipants(event.maxParticipants());
                if (event.scheduledAt() != null) doc.setScheduledAt(event.scheduledAt());
                if (event.durationMinutes() != null) doc.setDurationMinutes(event.durationMinutes());
                if (event.coverImageUrl() != null) doc.setCoverImageUrl(event.coverImageUrl());
                if (event.rules() != null) doc.setRules(event.rules());
                if (event.tags() != null) doc.setTags(event.tags());
                doc.setDeleted(event.deleted());
            });
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        syncErrorHandler.handle("DebateStartedEvent for debateId=" + event.debateId(), () -> {
            withSession(event.debateId(), doc -> {
                doc.setStatus(event.status());
                doc.setStartedAt(event.startedAt());
            });
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        syncErrorHandler.handle("DebateCompletedEvent for debateId=" + event.debateId(), () -> {
            withSession(event.debateId(), doc -> {
                doc.setStatus(event.status());
                doc.setEndedAt(event.endedAt());
            });
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        syncErrorHandler.handle("DebateCancelledEvent for debateId=" + event.debateId(), () -> {
            withSession(event.debateId(), doc -> doc.setStatus(event.status()));
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateDeleted(DebateDeletedEvent event) {
        syncErrorHandler.handle("DebateDeletedEvent for debateId=" + event.debateId(), () -> {
            withSession(event.debateId(), doc -> doc.setDeleted(true));
        });
    }

    private void withSession(Integer debateId, Consumer<DebateSessionDocument> updater) {
        var doc = sessionRepository.findByDebateId(debateId).orElse(null);
        if (doc == null) {
            log.warn("DebateSessionDocument not found for debateId={}", debateId);
            outboxHelper.markProcessed(String.valueOf(debateId), AggregateType.DEBATE);
            return;
        }
        updater.accept(doc);
        sessionRepository.save(doc);
        outboxHelper.markProcessed(String.valueOf(debateId), AggregateType.DEBATE);
    }

    private UserEmbed resolveUserEmbed(Integer userId) {
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile != null) {
            return documentMapper.toUserEmbed(profile);
        }
        return UserEmbed.builder().userId(userId).build();
    }
}
