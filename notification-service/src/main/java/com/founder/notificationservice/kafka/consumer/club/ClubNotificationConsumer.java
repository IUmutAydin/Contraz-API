package com.founder.notificationservice.kafka.consumer.club;

import com.founder.notificationservice.entity.notification.NotificationType;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberAcceptedEvent;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberDeclinedEvent;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberInvitedEvent;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberJoinRequestedEvent;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberKickedEvent;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberModeratorAssignedEvent;
import com.founder.notificationservice.kafka.inbound.club.ClubMemberModeratorRemovedEvent;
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
@KafkaListener(topics = "club.events", groupId = "notification-club-sync", concurrency = "3")
public class ClubNotificationConsumer {

    private final NotificationEventSyncService notificationEventSyncService;

    @KafkaHandler
    public void handleClubMemberInvited(ClubMemberInvitedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_INVITED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler
    public void handleClubMemberAccepted(ClubMemberAcceptedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_ACCEPTED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler
    public void handleClubMemberJoinRequested(ClubMemberJoinRequestedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_JOIN_REQUESTED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler
    public void handleClubMemberDeclined(ClubMemberDeclinedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_DECLINED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler
    public void handleClubMemberKicked(ClubMemberKickedEvent event, ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_KICKED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler
    public void handleClubMemberModeratorAssigned(ClubMemberModeratorAssignedEvent event,
                                                   ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_MODERATOR_ASSIGNED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler
    public void handleClubMemberModeratorRemoved(ClubMemberModeratorRemovedEvent event,
                                                 ConsumerRecord<?, ?> record) {
        notificationEventSyncService.save(event, record, NotificationType.CLUB_MEMBER_MODERATOR_REMOVED,
                event.recipientUserIds(), event.actorUserId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown club event received: {}", event.getClass().getName());
    }
}
