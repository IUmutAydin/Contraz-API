package com.founder.userservice.kafka.outbox;

import com.founder.userservice.repository.outbox.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxCleanupScheduler {

    private final OutboxEventRepository outboxEventRepository;

    @Scheduled(cron = "0 0 */1 * * *")
    @Transactional
    public void cleanup() {
        var cutoff = Instant.now().minus(1, ChronoUnit.HOURS);
        outboxEventRepository.deleteOlderThan(cutoff);
        log.info("Cleaned up outbox events older than {}", cutoff);
    }
}
