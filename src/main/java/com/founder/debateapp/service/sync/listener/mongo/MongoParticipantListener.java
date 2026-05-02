package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.outbox.OutboxHelper;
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
public class MongoParticipantListener {

    private final ParticipantDocumentService participantDocumentService;
    private final OutboxHelper outboxHelper;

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
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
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
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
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
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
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
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantLeftEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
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
                    .event("JOIN_REQUESTED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantJoinRequestedEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        try {
            participantDocumentService.updateParticipantRole(event.debateId(),
                    event.participantId(), event.role());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder().userId(event.userId())
                            .firstName(event.firstName()).lastName(event.lastName())
                            .userName(event.userName()).build())
                    .event("MODERATOR_ASSIGNED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantModeratorAssignedEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        try {
            participantDocumentService.updateParticipantRole(event.debateId(),
                    event.participantId(), event.role());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder().userId(event.userId())
                            .firstName(event.firstName()).lastName(event.lastName())
                            .userName(event.userName()).build())
                    .event("MODERATOR_REMOVED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantModeratorRemovedEvent for participantId={}", event.participantId(), e);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        try {
            participantDocumentService.updateParticipantSide(event.debateId(),
                    event.participantId(), event.side());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(UserEmbed.builder().userId(event.userId()).build())
                    .event("SIDE_CHANGED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        } catch (Exception e) {
            log.error("Failed to sync ParticipantSideChangedEvent for participantId={}", event.participantId(), e);
        }
    }
}
