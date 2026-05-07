package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.document.debate.embed.EventItem;
import com.founder.debateapp.document.debate.embed.ParticipantItem;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.repository.mongo.MongoUserProfileRepository;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.sync.event.*;
import com.founder.debateapp.service.sync.listener.SyncErrorHandler;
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
    private final MongoUserProfileRepository userProfileRepository;
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        syncErrorHandler.handle("ParticipantJoinedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            var item = ParticipantItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .side(event.side())
                    .role(event.role())
                    .status(event.status())
                    .build();
            participantDocumentService.addParticipant(event.debateId(), item);
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("JOINED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        syncErrorHandler.handle("ParticipantInvitedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            var item = ParticipantItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .side(event.side())
                    .role(event.role())
                    .status(event.status())
                    .build();
            participantDocumentService.addParticipant(event.debateId(), item);
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("INVITED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        syncErrorHandler.handle("ParticipantAcceptedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("ACCEPTED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        syncErrorHandler.handle("ParticipantDeclinedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(buildUserEmbed(event.userId()))
                    .event("DECLINED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        syncErrorHandler.handle("ParticipantLeftEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(buildUserEmbed(event.userId()))
                    .event("LEFT")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        syncErrorHandler.handle("ParticipantKickedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("KICKED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        syncErrorHandler.handle("ParticipantJoinRequestedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            var item = ParticipantItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .side(event.side())
                    .role(event.role())
                    .status(event.status())
                    .build();
            participantDocumentService.addParticipant(event.debateId(), item);
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("JOIN_REQUESTED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorAssignedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            participantDocumentService.updateParticipantRole(event.debateId(),
                    event.participantId(), event.role());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("MODERATOR_ASSIGNED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorRemovedEvent for participantId=" + event.participantId(), () -> {
            var user = buildUserEmbed(event.userId());
            participantDocumentService.updateParticipantRole(event.debateId(),
                    event.participantId(), event.role());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(user)
                    .event("MODERATOR_REMOVED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        syncErrorHandler.handle("ParticipantSideChangedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantSide(event.debateId(),
                    event.participantId(), event.side());
            participantDocumentService.addEvent(event.debateId(), EventItem.builder()
                    .participantId(event.participantId())
                    .user(buildUserEmbed(event.userId()))
                    .event("SIDE_CHANGED")
                    .timestamp(Instant.now())
                    .build());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    private UserEmbed buildUserEmbed(Integer userId) {
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile != null) {
            return UserEmbed.builder()
                    .userId(userId)
                    .firstName(profile.getFirstName())
                    .lastName(profile.getLastName())
                    .userName(profile.getUserName())
                    .build();
        }
        return UserEmbed.builder().userId(userId).build();
    }
}
