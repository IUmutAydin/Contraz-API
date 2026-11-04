package com.founder.debateservice.unit.service.livekit;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.livekit.LiveKitTokenService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LiveKitTokenServiceTest {

    private static final Integer USER_ID = 1;
    private static final Integer DEBATE_ID = 100;
    private static final List<String> ROLES = List.of("CREATOR", "MODERATOR", "PARTICIPANT", "OBSERVER");

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private UserProfileCacheService userProfileCacheService;

    private LiveKitTokenService tokenService;

    @BeforeEach
    void setUp() {
        LiveKitProperties properties = new LiveKitProperties();
        properties.setUrl("https://livekit.example.com");
        properties.setApiKey("test-api-key");
        properties.setApiSecret("test-api-secret");
        properties.setRoomPrefix("debate:");
        properties.setTokenTtlMinutes(15);
        properties.setBudgetSeconds(180);
        tokenService = new LiveKitTokenService(properties, userProfileCacheService,
                Mappers.getMapper(VoiceAttributesMapper.class));
    }

    private void givenProfile(String firstName, String lastName) {
        when(userProfileCacheService.getOrLoad(USER_ID))
                .thenReturn(CachedUserProfileDocument.builder()
                        .userId(USER_ID)
                        .firstName(firstName)
                        .lastName(lastName)
                        .build());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> videoClaims(VoiceTokenResponse response) throws Exception {
        return (Map<String, Object>) payload(response.token()).get("video");
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> attributeClaims(VoiceTokenResponse response) throws Exception {
        return (Map<String, String>) payload(response.token()).get("attributes");
    }

    private Map<String, Object> payload(String jwt) throws Exception {
        byte[] decoded = Base64.getUrlDecoder().decode(jwt.split("\\.")[1]);
        return objectMapper.readValue(decoded, new TypeReference<>() {
        });
    }

    private VoiceTokenResponse generateTokenFor(String role) {
        return tokenService.generateToken(USER_ID, DEBATE_ID, role, "FOR", "ACCEPTED");
    }

    @Test
    void generateToken_creatorAndModerator_canPublishTrue() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : List.of("CREATOR", "MODERATOR")) {
            VoiceTokenResponse result = generateTokenFor(role);

            assertThat(result.canPublish()).as(role + " response canPublish").isTrue();
            assertThat(videoClaims(result)).as(role + " video canPublish").containsEntry("canPublish", true);
        }
    }

    @Test
    void generateToken_acceptedRoles_canPublishFalse() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : List.of("PARTICIPANT", "OBSERVER")) {
            VoiceTokenResponse result = generateTokenFor(role);

            assertThat(result.canPublish()).as(role + " response canPublish").isFalse();
            assertThat(videoClaims(result)).as(role + " video canPublish").containsEntry("canPublish", false);
        }
    }

    @Test
    void generateToken_allRoles_canSubscribeTrue() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : ROLES) {
            VoiceTokenResponse result = generateTokenFor(role);

            assertThat(result.canSubscribe()).as(role + " response canSubscribe").isTrue();
            assertThat(videoClaims(result)).as(role + " video canSubscribe").containsEntry("canSubscribe", true);
        }
    }

    @Test
    void generateToken_creator_roomAdminTrue() throws Exception {
        givenProfile("Jane", "Doe");

        VoiceTokenResponse result = generateTokenFor("CREATOR");

        assertThat(videoClaims(result)).containsEntry("roomAdmin", true);
    }

    @Test
    void generateToken_nonCreatorRoles_roomAdminFalse() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : List.of("MODERATOR", "PARTICIPANT", "OBSERVER")) {
            assertThat(videoClaims(generateTokenFor(role)))
                    .as(role + " roomAdmin")
                    .containsEntry("roomAdmin", false);
        }
    }

    @Test
    void generateToken_allRoles_neverGrantsPublishDataRoomRecordAndOwnMetadata() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : ROLES) {
            assertThat(videoClaims(generateTokenFor(role)))
                    .as(role + " restricted grants")
                    .doesNotContainKeys("canPublishData", "roomRecord", "canUpdateOwnMetadata");
        }
    }

    @Test
    void generateToken_allRoles_joinsOwnRoom() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : ROLES) {
            VoiceTokenResponse result = generateTokenFor(role);

            assertThat(result.roomName()).isEqualTo("debate:100");
            assertThat(videoClaims(result))
                    .as(role + " room grants")
                    .containsEntry("roomJoin", true)
                    .containsEntry("room", "debate:100");
        }
    }

    @Test
    void generateToken_allRoles_embedInitialVoiceStateAttributes() throws Exception {
        givenProfile("Jane", "Doe");

        for (String role : ROLES) {
            Map<String, String> attributes = attributeClaims(generateTokenFor(role));

            assertThat(attributes)
                    .as(role + " initial voice attributes")
                    .isNotNull()
                    .containsEntry("cz.v", "1")
                    .containsEntry("cz.role", role)
                    .containsEntry("cz.side", "FOR")
                    .containsEntry("cz.mic", "REVOKED")
                    .containsEntry("cz.hand", "0")
                    .containsEntry("cz.budget", "180")
                    .containsEntry("cz.budgetLeft", "180")
                    .doesNotContainKeys("cz.micBy", "cz.micAt", "cz.handAt", "cz.track");
        }
    }

    @Test
    void generateToken_embedsObservedSideInAttributes() throws Exception {
        givenProfile("Jane", "Doe");

        VoiceTokenResponse result = tokenService.generateToken(USER_ID, DEBATE_ID, "PARTICIPANT", "AGAINST", "ACCEPTED");

        assertThat(attributeClaims(result)).containsEntry("cz.side", "AGAINST");
    }

    @Test
    void generateToken_ttlIsFifteenMinutes() throws Exception {
        givenProfile("Jane", "Doe");
        Instant before = Instant.now();

        VoiceTokenResponse result = generateTokenFor("PARTICIPANT");

        Instant after = Instant.now();
        Number exp = (Number) payload(result.token()).get("exp");
        Instant tokenExpiration = Instant.ofEpochSecond(exp.longValue());

        assertThat(result.expiresAt())
                .isBetween(before.plusSeconds(900 - 5), after.plusSeconds(900 + 5));
        assertThat(tokenExpiration)
                .isBetween(before.plusSeconds(900 - 5), after.plusSeconds(900 + 5));
        assertThat(Duration.between(result.expiresAt(), tokenExpiration).abs())
                .isLessThan(Duration.ofSeconds(2));
    }

    @Test
    void generateToken_nameUsesProfileName() throws Exception {
        givenProfile("Jane", "Doe");

        VoiceTokenResponse result = generateTokenFor("MODERATOR");

        assertThat(payload(result.token())).containsEntry("name", "Jane Doe");
    }

    @Test
    void generateToken_profileMissing_fallsBackToUserIdName() throws Exception {
        when(userProfileCacheService.getOrLoad(USER_ID)).thenReturn(null);

        VoiceTokenResponse result = generateTokenFor("CREATOR");

        assertThat(payload(result.token())).containsEntry("name", String.valueOf(USER_ID));
    }

    @Test
    void generateToken_blankProfileName_fallsBackToUserIdName() throws Exception {
        givenProfile(null, null);

        VoiceTokenResponse result = generateTokenFor("OBSERVER");

        assertThat(payload(result.token())).containsEntry("name", String.valueOf(USER_ID));
    }

    @Test
    void generateToken_setsCorrectIdentity() throws Exception {
        when(userProfileCacheService.getOrLoad(42)).thenReturn(null);

        VoiceTokenResponse result = tokenService.generateToken(42, DEBATE_ID, "CREATOR", "FOR", "ACCEPTED");

        assertThat(result.roomName()).isEqualTo("debate:100");
        assertThat(payload(result.token())).containsEntry("sub", "42");
    }

    @Test
    void generateToken_tokenIsNonBlankAndExpiresAtInFuture() {
        givenProfile("Jane", "Doe");

        VoiceTokenResponse result = generateTokenFor("CREATOR");

        assertThat(result.token()).isNotBlank();
        assertThat(result.expiresAt()).isAfter(Instant.now());
        assertThat(result.url()).isEqualTo("https://livekit.example.com");
    }
}
