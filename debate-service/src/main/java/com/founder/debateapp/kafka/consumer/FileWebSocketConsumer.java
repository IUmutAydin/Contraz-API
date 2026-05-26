package com.founder.debateapp.kafka.consumer;

import com.founder.debateapp.kafka.inbound.FileDeletedEvent;
import com.founder.debateapp.kafka.inbound.FileUploadedEvent;
import com.founder.debateapp.websocket.publisher.WsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "file.events", groupId = "debate-file-sync", concurrency = "3")
public class FileWebSocketConsumer {

    private final WsPublisher wsPublisher;

    @KafkaHandler
    public void handleFileUploaded(FileUploadedEvent event) {
        wsPublisher.publishToDebate(event.debateId(), "FILE_UPLOADED", event);
    }

    @KafkaHandler
    public void handleFileDeleted(FileDeletedEvent event) {
        wsPublisher.publishToDebate(event.debateId(), "FILE_DELETED", event);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("FileWebSocketConsumer: ignored event: {}", event.getClass().getSimpleName());
    }
}
