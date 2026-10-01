package com.founder.notificationservice.kafka.consumer.user;

import com.founder.notificationservice.kafka.inbound.user.UserDeactivatedEvent;
import com.founder.notificationservice.kafka.inbound.user.UserDeletedEvent;
import com.founder.notificationservice.kafka.inbound.user.UserReactivatedEvent;
import com.founder.notificationservice.repository.notification.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "user.events", groupId = "notification-user-sync", concurrency = "1")
public class UserEventConsumer {

    private final NotificationRepository notificationRepository;

    @KafkaHandler
    public void handleUserDeleted(UserDeletedEvent event) {
        notificationRepository.deleteAllByUserId(event.userId());
        log.info("Deleted notifications for user: userId={}", event.userId());
    }

    @KafkaHandler
    public void handleUserDeactivated(UserDeactivatedEvent event) {
        log.info("Preserved notifications for deactivated user: userId={}", event.userId());
    }

    @KafkaHandler
    public void handleUserReactivated(UserReactivatedEvent event) {
        log.info("Preserved notifications for reactivated user: userId={}", event.userId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown user event received: {}", event.getClass().getName());
    }
}
