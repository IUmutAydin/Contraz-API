package com.founder.notificationservice.kafka.consumer;

import com.founder.notificationservice.event.DebateCancelledNotificationEvent;
import com.founder.notificationservice.event.DebateCompletedNotificationEvent;
import com.founder.notificationservice.event.DebateDepletedNotificationEvent;
import com.founder.notificationservice.event.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.ParticipantAcceptedNotificationEvent;
import com.founder.notificationservice.event.ParticipantDeclinedNotificationEvent;
import com.founder.notificationservice.event.ParticipantInvitedNotificationEvent;
import com.founder.notificationservice.event.ParticipantJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.ParticipantKickedNotificationEvent;
import com.founder.notificationservice.event.ParticipantModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.ParticipantModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.ParticipantSideChangedNotificationEvent;
import com.founder.notificationservice.event.UserFollowedNotificationEvent;
import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "notification.events", groupId = "notification-service-ws-sync", concurrency = "3")
public class NotificationWebSocketConsumer {

    private final WsPublisher wsPublisher;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.DEBATE_STARTED, event, record);
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.DEBATE_COMPLETED, event, record);
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.DEBATE_CANCELLED, event, record);
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.DEBATE_DEPLETED, event, record);
    }

    @KafkaHandler
    public void handleParticipantInvited(ParticipantInvitedNotificationEvent event,
                                         ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_INVITED, event, record);
    }

    @KafkaHandler
    public void handleParticipantAccepted(ParticipantAcceptedNotificationEvent event,
                                          ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_ACCEPTED, event, record);
    }

    @KafkaHandler
    public void handleParticipantJoinRequested(ParticipantJoinRequestedNotificationEvent event,
                                               ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_JOIN_REQUESTED, event, record);
    }

    @KafkaHandler
    public void handleParticipantDeclined(ParticipantDeclinedNotificationEvent event,
                                          ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_DECLINED, event, record);
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedNotificationEvent event,
                                        ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_KICKED, event, record);
    }

    @KafkaHandler
    public void handleParticipantModeratorAssigned(ParticipantModeratorAssignedNotificationEvent event,
                                                    ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_MODERATOR_ASSIGNED, event, record);
    }

    @KafkaHandler
    public void handleParticipantModeratorRemoved(ParticipantModeratorRemovedNotificationEvent event,
                                                  ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_MODERATOR_REMOVED, event, record);
    }

    @KafkaHandler
    public void handleParticipantSideChanged(ParticipantSideChangedNotificationEvent event,
                                             ConsumerRecord<?, ?> record) {
        publish(NotificationType.PARTICIPANT_SIDE_CHANGED, event, record);
    }

    @KafkaHandler
    public void handleUserFollowed(UserFollowedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.USER_FOLLOWED, event, record);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("Notification WebSocket consumer ignored event: {}", event.getClass().getName());
    }

    private void publish(NotificationType eventType, Object event, ConsumerRecord<?, ?> record) {
        var recipientUserId = Integer.valueOf(String.valueOf(record.key()));
        wsPublisher.notifyUser(recipientUserId, eventType.name(), event);
        log.debug("Published notification over WebSocket: eventType={}, recipientUserId={}",
                eventType, recipientUserId);
    }
}
