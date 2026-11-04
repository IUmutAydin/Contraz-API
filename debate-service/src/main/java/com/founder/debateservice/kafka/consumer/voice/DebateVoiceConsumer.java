package com.founder.debateservice.kafka.consumer.voice;

import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.VoiceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "debate.events", groupId = "debate-livekit-sync", concurrency = "1")
public class DebateVoiceConsumer {

    private final LiveKitRoomService roomService;
    private final VoiceService voiceService;

    @KafkaHandler
    public void handleDebateStarted(DebateStartedEvent event) {
        var settings = voiceService.findRoomSettings(event.debateId());
        if (settings.isEmpty()) {
            log.warn("Skipped LiveKit room creation, debate not found: id={}", event.debateId());
            return;
        }
        roomService.createRoom(event.debateId(), settings.get().maxParticipants() + 1, settings.get().metadata());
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
