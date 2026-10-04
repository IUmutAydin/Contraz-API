package com.founder.notificationservice.kafka.consumer.debate;

import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.inbound.debate.DebateCancelledEvent;
import com.founder.notificationservice.kafka.inbound.debate.DebateCompletedEvent;
import com.founder.notificationservice.kafka.inbound.debate.DebateDepletedEvent;
import com.founder.notificationservice.kafka.inbound.debate.DebateStartedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantAcceptedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantDeclinedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantInvitedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantJoinRequestedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantKickedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantModeratorAssignedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantModeratorRemovedEvent;
import com.founder.notificationservice.kafka.inbound.participant.ParticipantSideChangedEvent;
import com.founder.notificationservice.service.notification.NotificationEventSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "notification-debate-sync", concurrency = "1")
public class DebateNotificationConsumer {

    private final NotificationEventSyncService notificationEventSyncService;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.DEBATE_STARTED,
                event.recipientUserIds());
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.DEBATE_COMPLETED,
                event.recipientUserIds());
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.DEBATE_CANCELLED,
                event.recipientUserIds());
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.DEBATE_DEPLETED,
                event.recipientUserIds());
    }

    @KafkaHandler
    public void handleParticipantInvited(ParticipantInvitedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_INVITED,
                event.userId());
    }

    @KafkaHandler
    public void handleParticipantAccepted(ParticipantAcceptedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_ACCEPTED,
                event.userId());
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_KICKED,
                event.userId());
    }

    @KafkaHandler
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedEvent event,
                                                    ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_MODERATOR_ASSIGNED,
                event.userId());
    }

    @KafkaHandler
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedEvent event,
                                                  ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_MODERATOR_REMOVED,
                event.userId());
    }

    @KafkaHandler
    public void handleParticipantSideChanged(ParticipantSideChangedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_SIDE_CHANGED,
                event.userId());
    }

    @KafkaHandler
    public void handleParticipantJoinRequested(ParticipantJoinRequestedEvent event,
                                               ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_JOIN_REQUESTED,
                event.recipientUserIds());
    }

    @KafkaHandler
    public void handleParticipantDeclined(ParticipantDeclinedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.PARTICIPANT_DECLINED,
                event.recipientUserIds());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown debate notification event received: {}", event.getClass().getName());
    }
}
