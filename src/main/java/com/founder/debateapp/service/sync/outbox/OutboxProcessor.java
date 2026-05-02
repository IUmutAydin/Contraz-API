package com.founder.debateapp.service.sync.outbox;

import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.event.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxProcessor {

    private final OutboxEventRepository outboxRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate transactionTemplate;

    private static final Map<EventType, Class<?>> EVENT_CLASS_MAP;

    static {
        EVENT_CLASS_MAP = new EnumMap<>(EventType.class);
        EVENT_CLASS_MAP.put(EventType.USER_CREATED, UserCreatedEvent.class);
        EVENT_CLASS_MAP.put(EventType.USER_UPDATED, UserUpdatedEvent.class);
        EVENT_CLASS_MAP.put(EventType.USER_SOFT_DELETED, UserSoftDeletedEvent.class);
        EVENT_CLASS_MAP.put(EventType.USER_DELETED, UserDeletedEvent.class);
        EVENT_CLASS_MAP.put(EventType.PROFILE_CREATED, ProfileCreatedEvent.class);
        EVENT_CLASS_MAP.put(EventType.PROFILE_UPDATED, ProfileUpdatedEvent.class);
        EVENT_CLASS_MAP.put(EventType.DEBATE_CREATED, DebateCreatedEvent.class);
        EVENT_CLASS_MAP.put(EventType.DEBATE_UPDATED, DebateUpdatedEvent.class);
        EVENT_CLASS_MAP.put(EventType.DEBATE_STARTED, DebateStartedEvent.class);
        EVENT_CLASS_MAP.put(EventType.DEBATE_COMPLETED, DebateCompletedEvent.class);
        EVENT_CLASS_MAP.put(EventType.DEBATE_CANCELLED, DebateCancelledEvent.class);
        EVENT_CLASS_MAP.put(EventType.PARTICIPANT_INVITED, ParticipantInvitedEvent.class);
        EVENT_CLASS_MAP.put(EventType.PARTICIPANT_ACCEPTED, ParticipantAcceptedEvent.class);
        EVENT_CLASS_MAP.put(EventType.PARTICIPANT_LEFT, ParticipantLeftEvent.class);
        EVENT_CLASS_MAP.put(EventType.PARTICIPANT_JOINED, ParticipantJoinedEvent.class);
        EVENT_CLASS_MAP.put(EventType.PARTICIPANT_SIDE_CHANGED, ParticipantSideChangedEvent.class);
        EVENT_CLASS_MAP.put(EventType.VOTE_CAST, VoteCastEvent.class);
    }

    @Scheduled(fixedDelay = 30000, initialDelay = 2000)
    public void processPendingEvents() {
        var pending = outboxRepository
                .findAllByProcessedFalseOrderByCreatedAtAsc(PageRequest.of(0, 100));

        for (var event : pending) {
            processSingleEvent(event);
        }
    }

    private void processSingleEvent(OutboxEvent event) {
        transactionTemplate.executeWithoutResult(status -> {
            try {
                var appEvent = deserializeEvent(event);
                if (appEvent == null) {
                    return;
                }

                var reloaded = outboxRepository.findById(event.getId())
                        .filter(e -> !e.isProcessed())
                        .orElse(null);

                if (reloaded == null) {
                    return;
                }

                eventPublisher.publishEvent(appEvent);
            } catch (Exception e) {
                log.error("Outbox recovery failed for eventId={}, type={}",
                        event.getId(), event.getEventType(), e);
                status.setRollbackOnly();
            }
        });
    }

    private Object deserializeEvent(OutboxEvent event) {
        var eventClass = EVENT_CLASS_MAP.get(event.getEventType());
        if (eventClass == null) {
            log.warn("No class mapping for event type: {}", event.getEventType());
            return null;
        }
        try {
            return objectMapper.readValue(event.getPayload(), eventClass);
        } catch (Exception e) {
            log.error("Failed to deserialize outbox event id={}, type={}",
                    event.getId(), event.getEventType(), e);
            return null;
        }
    }
}
