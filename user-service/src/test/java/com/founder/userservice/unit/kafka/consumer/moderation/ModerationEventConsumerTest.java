package com.founder.userservice.unit.kafka.consumer.moderation;

import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.kafka.consumer.moderation.ModerationEventConsumer;
import com.founder.userservice.kafka.inbound.moderation.ModerationReportCreatedEvent;
import com.founder.userservice.service.moderation.ModerationReportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ModerationEventConsumerTest {

    @Mock
    private ModerationReportService reportService;
    @InjectMocks
    private ModerationEventConsumer consumer;

    @Test
    void handleReportCreated_delegatesToReportService() {
        var event = new ModerationReportCreatedEvent(
                UUID.randomUUID(), 10, ModerationTargetType.DEBATE, "42", 20,
                "HARASSMENT", "description", "{}", Instant.now());

        consumer.handle(event);

        verify(reportService).saveReport(event);
    }

}
