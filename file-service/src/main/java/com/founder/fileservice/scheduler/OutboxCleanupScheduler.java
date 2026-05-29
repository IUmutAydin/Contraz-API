package com.founder.fileservice.scheduler;

import com.founder.fileservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxCleanupScheduler {

    @Value("${file.cleanup.outbox-retention-days:7}")
    private int outboxRetentionDays;

    private final OutboxEventRepository outboxEventRepository;

    @Scheduled(fixedDelayString = "${file.cleanup.outbox-interval-ms:86400000}")
    public void cleanupOldOutboxEvents() {
        var cutoff = Instant.now().minus(Duration.ofDays(outboxRetentionDays));
        var deleted = outboxEventRepository.deleteByCreatedAtBefore(cutoff);
        if (deleted > 0) {
            log.info("Cleaned up {} outbox events older than {} days", deleted, outboxRetentionDays);
        }
    }
}
