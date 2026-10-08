package com.founder.notificationservice.kafka.outbox;

import com.founder.notificationservice.repository.notification.NotificationRepository;
import com.founder.notificationservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxCleanupScheduler {

    @Value("${notification.scheduler.outbox-retention-hours:1}")
    private int outboxRetentionHours;

    @Value("${notification.scheduler.notification-retention-days:7}")
    private int notificationRetentionDays;

    private final OutboxEventRepository outboxEventRepository;
    private final NotificationRepository notificationRepository;

    @Scheduled(
            fixedDelayString = "${notification.scheduler.outbox-cleanup-interval-ms:3600000}",
            initialDelayString = "${notification.scheduler.outbox-cleanup-initial-delay-ms:0}"
    )
    @Transactional
    public void cleanup() {
        var now = Instant.now();
        var outboxCutoff = now.minus(outboxRetentionHours, ChronoUnit.HOURS);
        var notificationCutoff = now.minus(notificationRetentionDays, ChronoUnit.DAYS);
        outboxEventRepository.deleteOlderThan(outboxCutoff);
        var deletedNotifications = notificationRepository.deleteBefore(notificationCutoff);
        log.info("Cleaned up outbox events older than {} and deleted {} notifications older than {}",
                outboxCutoff, deletedNotifications, notificationCutoff);
    }
}
