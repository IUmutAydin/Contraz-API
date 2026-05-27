package com.founder.fileservice.scheduler;

import com.founder.fileservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxCleanupScheduler {

    private static final int RETENTION_DAYS = 7;
    private final OutboxEventRepository outboxEventRepository;

    @Scheduled(fixedDelayString = "${file.cleanup.outbox-interval-ms:86400000}")
    public void cleanupOldOutboxEvents() {
        var cutoff = Instant.now().minus(Duration.ofDays(RETENTION_DAYS));
        var deleted = outboxEventRepository.deleteByCreatedAtBefore(cutoff);
        if (deleted > 0) {
            log.info("Cleaned up {} outbox events older than {} days", deleted, RETENTION_DAYS);
        }
    }
}
