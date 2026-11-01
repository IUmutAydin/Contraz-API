package com.founder.debateservice.unit.controller.debate;

import com.founder.debateservice.controller.debate.VoiceController;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.exception.error.voice.VoiceException;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.livekit.VoiceService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static com.founder.debateservice.exception.handler.BusinessErrorCodes.VOICE_ACTION_FORBIDDEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VoiceControllerTest {

    private static final Integer USER_ID = 42;

    @Mock
    private VoiceService voiceService;

    @InjectMocks
    private VoiceController voiceController;

    private UserPrincipal currentUser() {
        return UserPrincipal.of(USER_ID, List.of());
    }

    private VoiceTokenResponse tokenResponse(String token) {
        return VoiceTokenResponse.builder()
                .token(token)
                .url("https://livekit.example.com")
                .roomName("debate:1")
                .expiresAt(Instant.now().plusSeconds(900))
                .canPublish(false)
                .canSubscribe(true)
                .build();
    }

    @Test
    void getVoiceToken_shouldReturnTokenResponse() {
        var expected = tokenResponse("jwt-token");
        when(voiceService.generateToken(1, USER_ID)).thenReturn(expected);

        var result = voiceController.getVoiceToken(currentUser(), 1);

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(result.getBody().token()).isEqualTo("jwt-token");
        verify(voiceService).generateToken(1, USER_ID);
    }

    @Test
    void refreshVoiceToken_shouldReturnTokenResponse() {
        var expected = tokenResponse("refreshed-token");
        when(voiceService.refreshToken(1, USER_ID)).thenReturn(expected);

        var result = voiceController.refreshVoiceToken(currentUser(), 1);

        assertThat(result.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(result.getBody().token()).isEqualTo("refreshed-token");
        verify(voiceService).refreshToken(1, USER_ID);
    }

    @Test
    void refreshVoiceToken_kickedParticipant_throwsVoiceActionForbidden() {
        when(voiceService.refreshToken(1, USER_ID)).thenThrow(new VoiceException(VOICE_ACTION_FORBIDDEN));

        assertThatThrownBy(() -> voiceController.refreshVoiceToken(currentUser(), 1))
                .isInstanceOfSatisfying(VoiceException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(VOICE_ACTION_FORBIDDEN));
    }
}
