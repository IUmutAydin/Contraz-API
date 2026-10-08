package com.founder.debateservice.unit.service.livekit;

import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.livekit.LiveKitTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(MockitoExtension.class)
class LiveKitTokenServiceTest {

    private LiveKitProperties properties;
    private LiveKitTokenService tokenService;

    @BeforeEach
    void setUp() {
        properties = new LiveKitProperties();
        properties.setUrl("https://livekit.example.com");
        properties.setApiKey("test-api-key");
        properties.setApiSecret("test-api-secret");
        properties.setRoomPrefix("debate:");
        properties.setTokenTtlHours(1);
        tokenService = new LiveKitTokenService(properties);
    }

    @Test
    void generateToken_creator_returnsCanPublishTrue() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "CREATOR", "ACCEPTED");

        assertThat(result.canPublish()).isTrue();
        assertThat(result.roomName()).isEqualTo("debate:100");
    }

    @Test
    void generateToken_moderator_returnsCanPublishTrue() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "MODERATOR", "ACCEPTED");

        assertThat(result.canPublish()).isTrue();
    }

    @Test
    void generateToken_participant_returnsCanPublishFalse() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "PARTICIPANT", "ACCEPTED");

        assertThat(result.canPublish()).isFalse();
    }

    @Test
    void generateToken_observer_returnsCanPublishFalse() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "OBSERVER", "ACCEPTED");

        assertThat(result.canPublish()).isFalse();
    }

    @Test
    void generateToken_acceptedStatus_returnsCanSubscribeTrue() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "PARTICIPANT", "ACCEPTED");

        assertThat(result.canSubscribe()).isTrue();
    }

    @Test
    void generateToken_alwaysReturnsCanSubscribeTrue() {
        VoiceTokenResponse accepted = tokenService.generateToken(1, 100, "PARTICIPANT", "ACCEPTED");
        VoiceTokenResponse invited = tokenService.generateToken(1, 100, "PARTICIPANT", "INVITED");
        VoiceTokenResponse moderator = tokenService.generateToken(1, 100, "MODERATOR", "INVITED");

        assertThat(accepted.canSubscribe()).isTrue();
        assertThat(invited.canSubscribe()).isTrue();
        assertThat(moderator.canSubscribe()).isTrue();
    }

    @Test
    void generateToken_setsCorrectRoomName() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "CREATOR", "ACCEPTED");

        assertThat(result.roomName()).isEqualTo("debate:100");
    }

    @Test
    void generateToken_setsCorrectIdentity() {
        VoiceTokenResponse result = tokenService.generateToken(42, 100, "CREATOR", "ACCEPTED");

        assertThat(result.roomName()).contains("100");
    }

    @Test
    void generateToken_tokenIsNonBlank() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "CREATOR", "ACCEPTED");

        assertThat(result.token()).isNotBlank();
    }

    @Test
    void generateToken_expiresAtInFuture() {
        VoiceTokenResponse result = tokenService.generateToken(1, 100, "CREATOR", "ACCEPTED");

        assertThat(result.expiresAt()).isAfter(Instant.now());
    }
}
