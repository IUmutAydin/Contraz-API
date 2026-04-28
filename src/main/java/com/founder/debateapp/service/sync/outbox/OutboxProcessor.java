package com.founder.debateapp.service.sync.outbox;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.entity.outbox.EventType;
import com.founder.debateapp.entity.outbox.OutboxEvent;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.service.sync.event.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutboxProcessor {

    private final OutboxEventRepository outboxRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @Scheduled(fixedDelay = 30000, initialDelay = 60000)
    public void processPendingEvents() {
        var pending = outboxRepository
                .findAllByProcessedFalseOrderByCreatedAtAsc(PageRequest.of(0, 100));

        for (var event : pending) {
            try {
                var appEvent = deserializeEvent(event);
                if (appEvent != null) {
                    eventPublisher.publishEvent(appEvent);
                }
                event.setProcessed(true);
                event.setProcessedAt(Instant.now());
                outboxRepository.save(event);
            } catch (Exception e) {
                log.error("Outbox recovery failed for eventId={}, type={}",
                        event.getId(), event.getEventType(), e);
            }
        }
    }

    private Object deserializeEvent(OutboxEvent event) {
        try {
            var json = objectMapper.writeValueAsString(event.getPayload());
            return switch (event.getEventType()) {
                case USER_CREATED -> objectMapper.readValue(json, UserCreatedEvent.class);
                case USER_UPDATED -> objectMapper.readValue(json, UserUpdatedEvent.class);
                case USER_DELETED -> objectMapper.readValue(json, UserDeletedEvent.class);
                case PROFILE_CREATED -> objectMapper.readValue(json, ProfileCreatedEvent.class);
                case PROFILE_UPDATED -> objectMapper.readValue(json, ProfileUpdatedEvent.class);
                case DEBATE_CREATED -> objectMapper.readValue(json, DebateCreatedEvent.class);
                case DEBATE_UPDATED -> objectMapper.readValue(json, DebateUpdatedEvent.class);
                case DEBATE_STARTED -> objectMapper.readValue(json, DebateStartedEvent.class);
                case DEBATE_COMPLETED -> objectMapper.readValue(json, DebateCompletedEvent.class);
                case DEBATE_CANCELLED -> objectMapper.readValue(json, DebateCancelledEvent.class);
                case PARTICIPANT_INVITED -> objectMapper.readValue(json, ParticipantInvitedEvent.class);
                case PARTICIPANT_ACCEPTED -> objectMapper.readValue(json, ParticipantAcceptedEvent.class);
                case PARTICIPANT_LEFT -> objectMapper.readValue(json, ParticipantLeftEvent.class);
                case VOTE_CAST -> objectMapper.readValue(json, VoteCastEvent.class);
                default -> {
                    log.warn("Unknown event type: {}", event.getEventType());
                    yield null;
                }
            };
        } catch (Exception e) {
            log.error("Failed to deserialize outbox event id={}, type={}",
                    event.getId(), event.getEventType(), e);
            return null;
        }
    }
}
