package com.founder.notificationservice.kafka.consumer.notification;

import com.founder.notificationservice.event.debate.DebateCancelledNotificationEvent;
import com.founder.notificationservice.event.debate.DebateCompletedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateDepletedNotificationEvent;
import com.founder.notificationservice.event.debate.DebateStartedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberAcceptedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberDeclinedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberInvitedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberKickedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.club.ClubMemberModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantAcceptedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantDeclinedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantInvitedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantJoinRequestedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantKickedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantModeratorAssignedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantModeratorRemovedNotificationEvent;
import com.founder.notificationservice.event.participant.ParticipantSideChangedNotificationEvent;
import com.founder.notificationservice.event.social.UserFollowedNotificationEvent;
import com.founder.notificationservice.event.moderation.ModerationNotificationEvent;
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
@KafkaListener(topics = "notification.events", groupId = "notification-websocket-sync", concurrency = "1")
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
    public void handleClubMemberInvited(ClubMemberInvitedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_INVITED, event, record);
    }

    @KafkaHandler
    public void handleClubMemberAccepted(ClubMemberAcceptedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_ACCEPTED, event, record);
    }

    @KafkaHandler
    public void handleClubMemberJoinRequested(ClubMemberJoinRequestedNotificationEvent event,
                                              ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_JOIN_REQUESTED, event, record);
    }

    @KafkaHandler
    public void handleClubMemberDeclined(ClubMemberDeclinedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_DECLINED, event, record);
    }

    @KafkaHandler
    public void handleClubMemberKicked(ClubMemberKickedNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_KICKED, event, record);
    }

    @KafkaHandler
    public void handleClubMemberModeratorAssigned(ClubMemberModeratorAssignedNotificationEvent event,
                                                   ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_MODERATOR_ASSIGNED, event, record);
    }

    @KafkaHandler
    public void handleClubMemberModeratorRemoved(ClubMemberModeratorRemovedNotificationEvent event,
                                                 ConsumerRecord<?, ?> record) {
        publish(NotificationType.CLUB_MEMBER_MODERATOR_REMOVED, event, record);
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

    @KafkaHandler
    public void handleModeration(ModerationNotificationEvent event, ConsumerRecord<?, ?> record) {
        publish(event.notificationType(), event, record);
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
