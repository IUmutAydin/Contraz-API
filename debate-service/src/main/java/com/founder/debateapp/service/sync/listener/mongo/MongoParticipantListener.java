package com.founder.debateapp.service.sync.listener.mongo;

import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.entity.outbox.AggregateType;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.mapper.EventMapper;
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

@Service
@RequiredArgsConstructor
@Slf4j
public class MongoParticipantListener {

    private final ParticipantDocumentService participantDocumentService;
    private final MongoUserProfileRepository userProfileRepository;
    private final DocumentMapper documentMapper;
    private final EventMapper eventMapper;
    private final OutboxHelper outboxHelper;
    private final SyncErrorHandler syncErrorHandler;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        syncErrorHandler.handle("ParticipantJoinedEvent for participantId=" + event.participantId(), () -> {
            var user = resolveUserEmbed(event.userId());
            participantDocumentService.addParticipant(event.debateId(), eventMapper.toParticipantItem(event, user));
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        syncErrorHandler.handle("ParticipantInvitedEvent for participantId=" + event.participantId(), () -> {
            var user = resolveUserEmbed(event.userId());
            participantDocumentService.addParticipant(event.debateId(), eventMapper.toParticipantItem(event, user));
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        syncErrorHandler.handle("ParticipantAcceptedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        syncErrorHandler.handle("ParticipantDeclinedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        syncErrorHandler.handle("ParticipantLeftEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        syncErrorHandler.handle("ParticipantKickedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantStatus(event.debateId(),
                    event.participantId(), event.status());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        syncErrorHandler.handle("ParticipantJoinRequestedEvent for participantId=" + event.participantId(), () -> {
            var user = resolveUserEmbed(event.userId());
            participantDocumentService.addParticipant(event.debateId(), eventMapper.toParticipantItem(event, user));
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorAssignedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantRole(event.debateId(),
                    event.participantId(), event.role());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        syncErrorHandler.handle("ParticipantModeratorRemovedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantRole(event.debateId(),
                    event.participantId(), event.role());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Async
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        syncErrorHandler.handle("ParticipantSideChangedEvent for participantId=" + event.participantId(), () -> {
            participantDocumentService.updateParticipantSide(event.debateId(),
                    event.participantId(), event.side());
            outboxHelper.markProcessed(String.valueOf(event.participantId()), AggregateType.PARTICIPANT);
        });
    }

    private UserEmbed resolveUserEmbed(Integer userId) {
        var profile = userProfileRepository.findByUserId(userId).orElse(null);
        if (profile != null) {
            return documentMapper.toUserEmbed(profile);
        }
        return UserEmbed.builder().userId(userId).build();
    }
}
