package com.founder.debateapp.kafka.consumer;

import com.founder.debateapp.event.DebateCancelledEvent;
import com.founder.debateapp.event.DebateCompletedEvent;
import com.founder.debateapp.event.DebateDepletedEvent;
import com.founder.debateapp.event.DebateStartedEvent;
import com.founder.debateapp.event.ParticipantKickedEvent;
import com.founder.debateapp.event.ParticipantLeftEvent;
import com.founder.debateapp.service.livekit.LiveKitRoomService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-voice-sync", concurrency = "3")
public class DebateVoiceConsumer {

    private final LiveKitRoomService roomService;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event) {
        roomService.createRoom(event.debateId());
        log.info("Voice room created for debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateCompleted(DebateCompletedEvent event) {
        roomService.closeRoom(event.debateId());
        log.info("Voice room closed for completed debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateCancelled(DebateCancelledEvent event) {
        roomService.closeRoom(event.debateId());
        log.info("Voice room closed for cancelled debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleDebateDepleted(DebateDepletedEvent event) {
        roomService.closeRoom(event.debateId());
        log.info("Voice room closed for depleted debate id={}", event.debateId());
    }

    @KafkaHandler
    public void handleParticipantLeft(ParticipantLeftEvent event) {
        roomService.removeParticipant(event.debateId(), event.userId());
        log.info("Voice participant removed on leave: debateId={}, userId={}", event.debateId(), event.userId());
    }

    @KafkaHandler
    public void handleParticipantKicked(ParticipantKickedEvent event) {
        roomService.removeParticipant(event.debateId(), event.userId());
        log.info("Voice participant removed on kick: debateId={}, userId={}", event.debateId(), event.userId());
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.debug("DebateVoiceConsumer: ignored event: {}", event.getClass().getSimpleName());
    }
}
