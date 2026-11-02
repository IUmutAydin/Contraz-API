package com.founder.debateservice.unit.kafka.outbox;

import com.founder.debateservice.kafka.outbox.OutboxCleanupScheduler;
import com.founder.debateservice.repository.outbox.OutboxEventRepository;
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
    void cleanup_shouldUseTwentyFourHourRetention() {
        ReflectionTestUtils.setField(scheduler, "outboxRetentionHours", 24);

        scheduler.cleanup();

        var captor = ArgumentCaptor.forClass(Instant.class);
        verify(outboxEventRepository).deleteOlderThan(captor.capture());
        var expectedCutoff = Instant.now().minus(24, ChronoUnit.HOURS);
        assertThat(captor.getValue()).isBetween(expectedCutoff.minusSeconds(5), expectedCutoff.plusSeconds(5));
    }

    @Test
    void cleanup_shouldDeleteNothingBeforeCutoff() {
        ReflectionTestUtils.setField(scheduler, "outboxRetentionHours", 24);

        scheduler.cleanup();

        var captor = ArgumentCaptor.forClass(Instant.class);
        verify(outboxEventRepository).deleteOlderThan(captor.capture());
        assertThat(Instant.now().isAfter(captor.getValue())).isTrue();
    }
}
