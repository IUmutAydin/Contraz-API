package com.founder.debateapp.service.livekit;

import livekit.LivekitWebhook.WebhookEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class LiveKitWebhookService {

    public void handle(WebhookEvent event) {
        String eventType = event.getEvent();
        log.info("LiveKit webhook received: type={}", eventType);

        switch (eventType) {
            case "room_started" -> log.info("LiveKit room started: {}", event.getRoom().getName());
            case "room_finished" -> log.info("LiveKit room finished: {}", event.getRoom().getName());
            case "participant_joined" -> log.info("Participant joined room: room={}, participant={}",
                    event.getRoom().getName(), event.getParticipant().getIdentity());
            case "participant_left" -> log.info("Participant left room: room={}, participant={}",
                    event.getRoom().getName(), event.getParticipant().getIdentity());
            default -> log.debug("Unhandled LiveKit webhook event: {}", eventType);
        }
    }
}
