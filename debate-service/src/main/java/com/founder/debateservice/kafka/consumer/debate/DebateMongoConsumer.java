package com.founder.debateservice.kafka.consumer.debate;

import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.mapper.document.DocumentMapper;
import com.founder.debateservice.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateservice.service.document.DebateDocumentHelper;
import com.founder.debateservice.service.document.ParticipantDocumentService;
import com.founder.debateservice.service.document.SessionService;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateDeletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.debate.DebateUpdatedEvent;
import com.founder.debateservice.event.participant.ParticipantAcceptedEvent;
import com.founder.debateservice.event.participant.ParticipantDeclinedEvent;
import com.founder.debateservice.event.participant.ParticipantInvitedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinRequestedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.participant.ParticipantUnkickedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-mongo-sync", concurrency = "1")
public class DebateMongoConsumer {

    private final DebateSessionMongoRepository sessionRepository;
    private final ParticipantDocumentService participantDocumentService;
    private final DocumentMapper documentMapper;
    private final DebateDocumentHelper helper;
    private final SessionService sessionService;

    @KafkaHandler
    public void handleDebateCreated(DebateCreatedEvent event) {
        var creator = helper.resolveUserEmbed(event.creatorId());
        sessionRepository.save(documentMapper.toDebateSessionDocument(event, creator));

        var creatorItem = ParticipantItem.builder()
                .participantId(event.creatorParticipantId())
                .user(creator)
                .side(ParticipantSide.OBSERVER.name())
                .role(ParticipantRole.CREATOR.name())
                .status(ParticipantStatus.ACCEPTED.name())
                .build();
        participantDocumentService.addParticipant(event.debateId(), creatorItem);
    }

    @KafkaHandler
    public void handleDebateUpdated(DebateUpdatedEvent event) {
        sessionService.updateFromEvent(event);
    }

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event) {
        withSession(event.debateId(), doc -> {
            doc.setStatus(event.status());
            doc.setStartedAt(event.startedAt());
        });
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event) {
        withSession(event.debateId(), doc -> {
            doc.setStatus(event.status());
            doc.setEndedAt(event.endedAt());
        });
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event) {
        withSession(event.debateId(), doc -> {
            doc.setStatus(event.status());
            doc.setEndedAt(event.endedAt());
        });
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event) {
        withSession(event.debateId(), doc -> doc.setStatus(event.status()));
    }

    @KafkaHandler
    public void handleDebateDeleted(DebateDeletedEvent event) {
        withSession(event.debateId(), doc -> doc.setDeleted(true));
    }

    @KafkaHandler
    public void handleParticipantJoined(ParticipantJoinedEvent event) {
        var user = documentMapper.toUserEmbed(event);
        participantDocumentService.addParticipant(event.debateId(),
                documentMapper.toParticipantItem(event.participantId(), user, event.side(), event.role(), event.status()));
    }

    @KafkaHandler
    public void handleParticipantInvited(ParticipantInvitedEvent event) {
        var user = documentMapper.toUserEmbed(event);
        participantDocumentService.addParticipant(event.debateId(),
                documentMapper.toParticipantItem(event.participantId(), user, event.side(), event.role(), event.status()));
    }

    @KafkaHandler
    public void handleParticipantAccepted(ParticipantAcceptedEvent event) {
        participantDocumentService.updateParticipantStatus(event.debateId(), event.participantId(), event.status());
    }

    @KafkaHandler
    public void handleParticipantDeclined(ParticipantDeclinedEvent event) {
        participantDocumentService.updateParticipantStatus(event.debateId(), event.participantId(), event.status());
    }

    @KafkaHandler
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        participantDocumentService.updateParticipantStatusAndRole(
                event.debateId(), event.participantId(), event.status(),
                event.role() != null ? event.role() : ParticipantRole.PARTICIPANT.name());
        participantDocumentService.updateParticipantSide(
                event.debateId(), event.participantId(),
                event.side() != null ? event.side() : ParticipantSide.OBSERVER.name());
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        participantDocumentService.updateParticipantStatusAndRole(
                event.debateId(), event.participantId(), event.status(), event.role());
        participantDocumentService.updateParticipantSide(event.debateId(), event.participantId(), event.side());
    }

    @KafkaHandler
    public void handleParticipantUnkicked(ParticipantUnkickedEvent event) {
        if (event.role() == null) {
            participantDocumentService.updateParticipantStatus(event.debateId(), event.participantId(), event.status());
        } else {
            participantDocumentService.updateParticipantStatusAndRole(
                    event.debateId(), event.participantId(), event.status(), event.role());
        }
        participantDocumentService.updateParticipantSide(
                event.debateId(), event.participantId(),
                event.side() != null ? event.side() : ParticipantSide.OBSERVER.name());
    }

    @KafkaHandler
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event) {
        var user = documentMapper.toUserEmbed(event);
        participantDocumentService.addParticipant(event.debateId(),
                documentMapper.toParticipantItem(event.participantId(), user, event.side(), event.role(), event.status()));
    }

    @KafkaHandler
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event) {
        participantDocumentService.updateParticipantRole(event.debateId(), event.participantId(), event.role());
    }

    @KafkaHandler
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event) {
        participantDocumentService.updateParticipantRole(event.debateId(), event.participantId(), event.role());
    }

    @KafkaHandler
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event) {
        participantDocumentService.updateParticipantSide(event.debateId(), event.participantId(), event.side());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("DebateMongoConsumer: unknown event received: {}", event.getClass().getName());
    }

    private void withSession(Integer debateId, Consumer<DebateSessionDocument> updater) {
        var doc = sessionRepository.findByDebateIdIncludingDeleted(debateId).orElse(null);
        if (doc == null) {
            log.warn("DebateSessionDocument not found for debateId={}", debateId);
            return;
        }
        updater.accept(doc);
        sessionRepository.save(doc);
    }
}
