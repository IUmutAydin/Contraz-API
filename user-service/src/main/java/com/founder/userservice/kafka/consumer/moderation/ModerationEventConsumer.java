package com.founder.userservice.kafka.consumer.moderation;

import com.founder.userservice.kafka.inbound.moderation.ModerationReportCreatedEvent;
import com.founder.userservice.service.moderation.ModerationReportService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "moderation.events", groupId = "user-moderation-sync", concurrency = "1")
public class ModerationEventConsumer {

    private final ModerationReportService reportService;

    @KafkaHandler
    public void handle(ModerationReportCreatedEvent event) {
        reportService.saveReport(event);
        log.info("Processed moderation report: requestId={}, targetId={}",
                event.requestId(), event.targetId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("Ignored unknown moderation event: {}", event.getClass().getSimpleName());
    }
}
