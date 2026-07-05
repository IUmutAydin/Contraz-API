package com.founder.fileservice.unit.scheduler;

import com.founder.fileservice.repository.outbox.OutboxEventRepository;
import com.founder.fileservice.scheduler.OutboxCleanupScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class OutboxCleanupSchedulerTest {

    @Mock private OutboxEventRepository outboxEventRepository;

    @InjectMocks private OutboxCleanupScheduler scheduler;

    @Test
    void cleanup_callsDeleteOlderThanWithCorrectCutoff() {
        ReflectionTestUtils.setField(scheduler, "outboxRetentionHours", 7);

        scheduler.cleanup();

        var captor = ArgumentCaptor.forClass(Instant.class);
        verify(outboxEventRepository).deleteOlderThan(captor.capture());
        var cutoff = captor.getValue();
        assertThat(cutoff).isBefore(Instant.now());
        assertThat(cutoff).isAfter(Instant.now().minus(8, ChronoUnit.HOURS));
    }
}
