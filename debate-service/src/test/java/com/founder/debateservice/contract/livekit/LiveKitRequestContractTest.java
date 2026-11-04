package com.founder.debateservice.contract.livekit;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.document.redis.CachedUserProfileDocument;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.mapper.livekit.VoiceAttributesMapper;
import com.founder.debateservice.properties.LiveKitProperties;
import com.founder.debateservice.service.livekit.LiveKitRoomService;
import com.founder.debateservice.service.livekit.LiveKitTokenService;
import com.founder.debateservice.service.livekit.VoiceAttributesState;
import com.founder.debateservice.service.livekit.VoiceStateService;
import com.founder.debateservice.service.redis.UserProfileCacheService;
import com.google.protobuf.Message;
import com.google.protobuf.util.JsonFormat;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.livekit.server.RoomServiceClient;
import livekit.LivekitModels;
import livekit.LivekitRoom;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LiveKitRequestContractTest {

    private static final String API_KEY = "test-api-key";
    private static final String API_SECRET = "test-api-secret-test-api-secret-0123456789";
    private static final String UPDATE_PARTICIPANT_PATH = "/twirp/livekit.RoomService/UpdateParticipant";
    private static final String CREATE_ROOM_PATH = "/twirp/livekit.RoomService/CreateRoom";
    private static final String MUTE_PUBLISHED_TRACK_PATH = "/twirp/livekit.RoomService/MutePublishedTrack";
    private static final String LIST_PARTICIPANTS_PATH = "/twirp/livekit.RoomService/ListParticipants";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final VoiceAttributesMapper attributesMapper = Mappers.getMapper(VoiceAttributesMapper.class);
    private final SecretKey signingKey = Keys.hmacShaKeyFor(API_SECRET.getBytes(StandardCharsets.UTF_8));
    private final List<CapturedRequest> requests = new CopyOnWriteArrayList<>();

    private HttpServer server;
    private LiveKitRoomService roomService;
    private VoiceStateService voiceStateService;
    private LiveKitTokenService tokenService;

    @Mock
    private UserProfileCacheService userProfileCacheService;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::capture);
        server.start();
        int port = server.getAddress().getPort();

        LiveKitProperties properties = new LiveKitProperties();
        properties.setUrl("https://livekit.example.com");
        properties.setApiUrl("http://127.0.0.1:" + port);
        properties.setApiKey(API_KEY);
        properties.setApiSecret(API_SECRET);
        properties.setRoomPrefix("debate:");
        properties.setBudgetSeconds(180);

        roomService = new LiveKitRoomService(properties, RoomServiceClient.createClient(
                "http://127.0.0.1:" + port, API_KEY, API_SECRET, OkHttpClient::new));
        voiceStateService = new VoiceStateService(roomService, attributesMapper);
        tokenService = new LiveKitTokenService(properties, userProfileCacheService, attributesMapper);
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    private void capture(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readAllBytes();
        requests.add(new CapturedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(),
                exchange.getRequestHeaders().getFirst("Content-Type"),
                body));
        exchange.getResponseHeaders().set("Content-Type", "application/x-protobuf");
        exchange.sendResponseHeaders(200, 0);
        exchange.close();
    }

    @Test
    void updateMicState_grant_singleCallSendsGrantedPermissionAndExactAttributes() throws Exception {
        Map<String, String> attributes = attributesMapper.toAttributes(VoiceAttributesState.builder()
                .mic(VoiceAttributesMapper.MIC_GRANTED)
                .micBy(10)
                .micAt(1717200000L)
                .build());

        roomService.updateMicState(1, 42, true, attributes);

        assertThat(requests).hasSize(1);
        CapturedRequest request = requestOf(UPDATE_PARTICIPANT_PATH);
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.contentType()).contains("protobuf");
        LivekitRoom.UpdateParticipantRequest update = LivekitRoom.UpdateParticipantRequest
                .parseFrom(request.body());
        assertThat(update.getRoom()).isEqualTo("debate:1");
        assertThat(update.getIdentity()).isEqualTo("42");
        assertThat(update.getPermission().getCanPublish()).isTrue();
        assertThat(update.getPermission().getCanSubscribe()).isTrue();
        assertThat(update.getAttributesMap()).containsExactlyInAnyOrderEntriesOf(attributes);
        assertThat(jsonFields(update)).doesNotContainKey("metadata");
    }

    @Test
    void updateMicState_revoke_sendsCanPublishFalseAndRevokedMicAttributes() throws Exception {
        long before = Instant.now().getEpochSecond();

        voiceStateService.updateMic(1, 7, false, 20);

        assertThat(requests).hasSize(2);
        assertThat(requestOf(LIST_PARTICIPANTS_PATH)).isNotNull();
        CapturedRequest request = requestOf(UPDATE_PARTICIPANT_PATH);
        LivekitRoom.UpdateParticipantRequest update = LivekitRoom.UpdateParticipantRequest
                .parseFrom(request.body());
        assertThat(update.getRoom()).isEqualTo("debate:1");
        assertThat(update.getIdentity()).isEqualTo("7");
        assertThat(update.getPermission().getCanPublish()).isFalse();
        assertThat(update.getPermission().getCanSubscribe()).isTrue();
        Map<String, String> attributes = update.getAttributesMap();
        assertThat(attributes).containsOnlyKeys(
                VoiceAttributesMapper.SCHEMA_VERSION_KEY,
                VoiceAttributesMapper.MIC_KEY,
                VoiceAttributesMapper.MIC_BY_KEY,
                VoiceAttributesMapper.MIC_AT_KEY);
        assertThat(attributes)
                .containsEntry(VoiceAttributesMapper.SCHEMA_VERSION_KEY, VoiceAttributesMapper.SCHEMA_VERSION)
                .containsEntry(VoiceAttributesMapper.MIC_KEY, VoiceAttributesMapper.MIC_REVOKED)
                .containsEntry(VoiceAttributesMapper.MIC_BY_KEY, "20");
        assertThat(Long.parseLong(attributes.get(VoiceAttributesMapper.MIC_AT_KEY)))
                .isBetween(before, Instant.now().getEpochSecond());
        assertThat(requestOf(MUTE_PUBLISHED_TRACK_PATH)).isNull();
    }

    @Test
    void createRoom_sendsCreateRoomRequestWithDebateTimersAndMetadata() throws Exception {
        roomService.createRoom(44, 64, "topic: debate 44");

        assertThat(requests).hasSize(1);
        CapturedRequest request = requestOf(CREATE_ROOM_PATH);
        assertThat(request.method()).isEqualTo("POST");
        LivekitRoom.CreateRoomRequest createRoom = LivekitRoom.CreateRoomRequest
                .parseFrom(request.body());
        assertThat(createRoom.getName()).isEqualTo("debate:44");
        assertThat(createRoom.getEmptyTimeout()).isEqualTo(120);
        assertThat(createRoom.getDepartureTimeout()).isEqualTo(30);
        assertThat(createRoom.getMaxParticipants()).isEqualTo(64);
        assertThat(createRoom.getMetadata()).isEqualTo("topic: debate 44");
    }

    @Test
    void mutePublishedTrack_sendsMuteRoomTrackRequestWithMutedTrue() throws Exception {
        roomService.mutePublishedTrack(1, 42, "PA_track-1");

        assertThat(requests).hasSize(1);
        CapturedRequest request = requestOf(MUTE_PUBLISHED_TRACK_PATH);
        assertThat(request.method()).isEqualTo("POST");
        LivekitRoom.MuteRoomTrackRequest mute = LivekitRoom.MuteRoomTrackRequest
                .parseFrom(request.body());
        assertThat(mute.getRoom()).isEqualTo("debate:1");
        assertThat(mute.getIdentity()).isEqualTo("42");
        assertThat(mute.getTrackSid()).isEqualTo("PA_track-1");
        assertThat(mute.getMuted()).isTrue();
    }

    @Test
    void generateToken_embedsInitialVoiceAttributesInJwtClaims() throws Exception {
        when(userProfileCacheService.getOrLoad(42))
                .thenReturn(CachedUserProfileDocument.builder()
                        .userId(42)
                        .firstName("Jane")
                        .lastName("Doe")
                        .build());

        for (String role : List.of("CREATOR", "MODERATOR", "PARTICIPANT", "OBSERVER")) {
            VoiceTokenResponse response = tokenService.generateToken(42, 100, role, "FOR", "ACCEPTED");

            Claims claims = signedClaims(response.token());
            @SuppressWarnings("unchecked")
            Map<String, String> attributes = (Map<String, String>) claims.get("attributes");
            assertThat(attributes)
                    .as(role + " jwt attributes")
                    .isEqualTo(Map.of(
                            VoiceAttributesMapper.SCHEMA_VERSION_KEY, VoiceAttributesMapper.SCHEMA_VERSION,
                            VoiceAttributesMapper.ROLE_KEY, role,
                            VoiceAttributesMapper.SIDE_KEY, "FOR",
                            VoiceAttributesMapper.MIC_KEY, VoiceAttributesMapper.MIC_REVOKED,
                            VoiceAttributesMapper.HAND_KEY, "0",
                            VoiceAttributesMapper.BUDGET_KEY, "180",
                            VoiceAttributesMapper.BUDGET_LEFT_KEY, "180"));
        }
    }

    @Test
    void generateToken_videoCanPublishFollowsRoleMatrix() throws Exception {
        when(userProfileCacheService.getOrLoad(42))
                .thenReturn(CachedUserProfileDocument.builder()
                        .userId(42)
                        .firstName("Jane")
                        .lastName("Doe")
                        .build());

        for (String role : List.of("CREATOR", "MODERATOR")) {
            VoiceTokenResponse response = tokenService.generateToken(42, 100, role, "FOR", "ACCEPTED");
            assertThat(videoClaims(response.token()))
                    .as(role + " video.canPublish")
                    .containsEntry("canPublish", true)
                    .containsEntry("canSubscribe", true);
        }
        for (String role : List.of("PARTICIPANT", "OBSERVER")) {
            VoiceTokenResponse response = tokenService.generateToken(42, 100, role, "FOR", "ACCEPTED");
            assertThat(videoClaims(response.token()))
                    .as(role + " video.canPublish")
                    .containsEntry("canPublish", false)
                    .containsEntry("canSubscribe", true);
        }
    }

    private Claims signedClaims(String jwt) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(jwt)
                .getPayload();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> videoClaims(String jwt) {
        return (Map<String, Object>) signedClaims(jwt).get("video");
    }

    private Map<String, Object> jsonFields(Message request) throws Exception {
        String json = JsonFormat.printer()
                .omittingInsignificantWhitespace()
                .print(request);
        return objectMapper.readValue(json, new TypeReference<>() {
        });
    }

    private CapturedRequest requestOf(String path) {
        return requests.stream()
                .filter(request -> request.path().equals(path))
                .findFirst()
                .orElse(null);
    }

    private record CapturedRequest(String method, String path, String contentType, byte[] body) {
    }
}
