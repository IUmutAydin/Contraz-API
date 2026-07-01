package com.founder.debateapp.unit.service.livekit;

import com.founder.debateapp.service.livekit.LiveKitWebhookService;
import livekit.LivekitModels;
import livekit.LivekitWebhook;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;

@ExtendWith(MockitoExtension.class)
class LiveKitWebhookServiceTest {

    private final LiveKitWebhookService webhookService = new LiveKitWebhookService();

    @Test
    void handle_roomStarted_logsInfo() {
        var event = LivekitWebhook.WebhookEvent.newBuilder()
                .setEvent("room_started")
                .setRoom(LivekitModels.Room.newBuilder().setName("debate:1"))
                .build();

        assertThatCode(() -> webhookService.handle(event))
                .doesNotThrowAnyException();
    }

    @Test
    void handle_roomFinished_logsInfo() {
        var event = LivekitWebhook.WebhookEvent.newBuilder()
                .setEvent("room_finished")
                .setRoom(LivekitModels.Room.newBuilder().setName("debate:1"))
                .build();

        assertThatCode(() -> webhookService.handle(event))
                .doesNotThrowAnyException();
    }

    @Test
    void handle_participantJoined_logsInfo() {
        var event = LivekitWebhook.WebhookEvent.newBuilder()
                .setEvent("participant_joined")
                .setRoom(LivekitModels.Room.newBuilder().setName("debate:1"))
                .setParticipant(LivekitModels.ParticipantInfo.newBuilder().setIdentity("42"))
                .build();

        assertThatCode(() -> webhookService.handle(event))
                .doesNotThrowAnyException();
    }

    @Test
    void handle_participantLeft_logsInfo() {
        var event = LivekitWebhook.WebhookEvent.newBuilder()
                .setEvent("participant_left")
                .setRoom(LivekitModels.Room.newBuilder().setName("debate:1"))
                .setParticipant(LivekitModels.ParticipantInfo.newBuilder().setIdentity("42"))
                .build();

        assertThatCode(() -> webhookService.handle(event))
                .doesNotThrowAnyException();
    }

    @Test
    void handle_unknownEvent_logsDebug() {
        var event = LivekitWebhook.WebhookEvent.newBuilder()
                .setEvent("track_published")
                .build();

        assertThatCode(() -> webhookService.handle(event))
                .doesNotThrowAnyException();
    }
}
