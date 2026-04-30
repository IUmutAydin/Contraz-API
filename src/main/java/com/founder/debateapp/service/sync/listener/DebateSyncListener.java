package com.founder.debateapp.service.sync.listener;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.sync.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class DebateSyncListener {

    private final DebateSessionMongoRepository sessionRepository;
    private final ParticipantDocumentService participantDocumentService;
    private final OutboxEventRepository outboxRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCreated(DebateCreatedEvent event) {
        try {
            sessionRepository.save(DebateSessionDocument.builder()
                    .debateId(event.debateId())
                    .title(event.title())
                    .slug(event.slug())
                    .description(event.description())
                    .topic(event.topic())
                    .tags(event.tags() != null ? event.tags() : java.util.List.of())
                    .creator(UserEmbed.builder()
                            .userId(event.creatorId())
                            .firstName(event.creatorFirstName())
                            .lastName(event.creatorLastName())
                            .userName(event.creatorUserName())
                            .build())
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
            markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        } catch (Exception e) {
            log.error("Failed to sync DebateCreatedEvent for debateId={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        try {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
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
            sessionRepository.save(doc);
            markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        } catch (Exception e) {
            log.error("Failed to sync DebateUpdatedEvent for debateId={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateStarted(DebateStartedEvent event) {
        try {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setStatus(event.status());
            doc.setStartedAt(event.startedAt());
            sessionRepository.save(doc);
            markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        } catch (Exception e) {
            log.error("Failed to sync DebateStartedEvent for debateId={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCompleted(DebateCompletedEvent event) {
        try {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setStatus(event.status());
            doc.setEndedAt(event.endedAt());
            sessionRepository.save(doc);
            markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        } catch (Exception e) {
            log.error("Failed to sync DebateCompletedEvent for debateId={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleDebateCancelled(DebateCancelledEvent event) {
        try {
            var doc = sessionRepository.findByDebateId(event.debateId()).orElse(null);
            if (doc == null) {
                log.warn("DebateSessionDocument not found for debateId={}", event.debateId());
                markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
                return;
            }
            doc.setStatus(event.status());
            sessionRepository.save(doc);
            markProcessed(String.valueOf(event.debateId()), AggregateType.DEBATE);
        } catch (Exception e) {
            log.error("Failed to sync DebateCancelledEvent for debateId={}", event.debateId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        try {
            var item = ParticipantItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder()
                            .userId(event.userId())
                            .firstName(event.firstName())
                            .lastName(event.lastName())
                            .userName(event.userName())
                            .build())
                    .side(event.side())
                    .role(event.role())
                    .status(event.status())
                    .build();
            participantDocumentService.addParticipant(event.debateId(), item);
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(item.getUser())
                    .event("JOINED")
                    .timestamp(Instant.now())
                    .build());
            markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantJoinedEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        try {
            var item = ParticipantItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder()
                            .userId(event.userId())
                            .firstName(event.firstName())
                            .lastName(event.lastName())
                            .userName(event.userName())
                            .build())
                    .side(event.side())
                    .role(event.role())
                    .status(event.status())
                    .build();
            participantDocumentService.addParticipant(event.debateId(), item);
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(item.getUser())
                    .event("INVITED")
                    .timestamp(Instant.now())
                    .build());
            markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantInvitedEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        try {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder().userId(event.userId())
                            .firstName(event.firstName()).lastName(event.lastName())
                            .userName(event.userName()).build())
                    .event("ACCEPTED")
                    .timestamp(Instant.now())
                    .build());
            markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantAcceptedEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        try {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder().userId(event.userId()).build())
                    .event("LEFT")
                    .timestamp(Instant.now())
                    .build());
            markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantLeftEvent for participantId={}", event.participantId(), e);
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
