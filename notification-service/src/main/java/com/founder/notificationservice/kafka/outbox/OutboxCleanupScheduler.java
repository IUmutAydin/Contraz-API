package com.founder.notificationservice.kafka.outbox;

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

    private final OutboxEventRepository outboxEventRepository;

    @Scheduled(fixedDelayString = "${notification.scheduler.outbox-cleanup-interval-ms:3600000}")
    @Transactional
    public void cleanup() {
        var cutoff = Instant.now().minus(outboxRetentionHours, ChronoUnit.HOURS);
        outboxEventRepository.deleteOlderThan(cutoff);
        log.info("Cleaned up outbox events older than {}", cutoff);
    }
}
