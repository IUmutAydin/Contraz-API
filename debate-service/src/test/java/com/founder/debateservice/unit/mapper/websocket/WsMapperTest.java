package com.founder.debateservice.unit.mapper.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorAssignedEvent;
import com.founder.debateservice.event.participant.ParticipantModeratorRemovedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.participant.ParticipantUnkickedEvent;
import com.founder.debateservice.mapper.websocket.WsMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class WsMapperTest {

    private final WsMapper mapper = Mappers.getMapper(WsMapper.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    private void assertSerializedUserProfile(ParticipantResponse response) throws Exception {
        var user = objectMapper.readTree(objectMapper.writeValueAsString(response)).get("user");

        assertThat(user).isNotNull();
        assertThat(user.has("userId")).isTrue();
        assertThat(user.has("firstName")).isTrue();
        assertThat(user.has("lastName")).isTrue();
        assertThat(user.has("userName")).isTrue();
        assertThat(user.has("profilePictureId")).isTrue();
    }

    @Test
    void toParticipantResponse_enrichedEvent_shouldMapProfilePictureId() throws Exception {
        var event = new ParticipantJoinedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "FOR", "PARTICIPANT", "ACCEPTED");

        var response = mapper.toParticipantResponse(event);

        assertThat(response.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(objectMapper.writeValueAsString(response)).doesNotContain("\"previousSide\"");
    }

    @Test
    void toParticipantResponse_observerTransition_shouldPreserveBothSidesAndParticipantShape() throws Exception {
        var event = new ParticipantSideChangedEvent(1, 10, 20, "Jane", "Doe", "janedoe",
                "picture-20", "OBSERVER", "AGAINST", "MODERATOR", "ACCEPTED", "Test Debate");

        var payload = mapper.toParticipantResponse(event);

        assertThat(payload.id()).isEqualTo(1);
        assertThat(payload.user().userId()).isEqualTo(20);
        assertThat(payload.user().firstName()).isEqualTo("Jane");
        assertThat(payload.user().lastName()).isEqualTo("Doe");
        assertThat(payload.user().userName()).isEqualTo("janedoe");
        assertThat(payload.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(payload.previousSide()).isEqualTo("OBSERVER");
        assertThat(payload.side()).isEqualTo("AGAINST");
        assertThat(payload.role()).isEqualTo("MODERATOR");
        assertThat(payload.status()).isEqualTo("ACCEPTED");
        assertThat(objectMapper.writeValueAsString(payload)).contains("\"previousSide\":\"OBSERVER\"");
        assertSerializedUserProfile(payload);
    }

    @Test
    void toParticipantResponse_leftAndUnkicked_shouldMapCurrentStateAndStableUserShape() throws Exception {
        var left = mapper.toParticipantResponse(new ParticipantLeftEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "CREATOR", "LEFT"));
        var unkicked = mapper.toParticipantResponse(new ParticipantUnkickedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "LEFT"));

        assertThat(left.user().userId()).isEqualTo(20);
        assertThat(left.user().firstName()).isEqualTo("Jane");
        assertThat(left.user().lastName()).isEqualTo("Doe");
        assertThat(left.user().userName()).isEqualTo("janedoe");
        assertThat(left.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(left.side()).isEqualTo("OBSERVER");
        assertThat(left.role()).isEqualTo("CREATOR");
        assertThat(left.status()).isEqualTo("LEFT");
        assertThat(unkicked.side()).isEqualTo("OBSERVER");
        assertThat(unkicked.role()).isEqualTo("PARTICIPANT");
        assertThat(unkicked.status()).isEqualTo("LEFT");
        assertThat(unkicked.user().firstName()).isEqualTo("Jane");
        assertThat(unkicked.user().lastName()).isEqualTo("Doe");
        assertThat(unkicked.user().userName()).isEqualTo("janedoe");
        assertThat(unkicked.user().profilePictureId()).isEqualTo("picture-20");
        assertSerializedUserProfile(left);
        assertSerializedUserProfile(unkicked);
    }

    @Test
    void toParticipantResponse_moderatorEvents_shouldMapCurrentStateAndProfile() {
        var assigned = mapper.toParticipantResponse(new ParticipantModeratorAssignedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "FOR", "MODERATOR", "ACCEPTED", "Test Debate"));
        var removed = mapper.toParticipantResponse(new ParticipantModeratorRemovedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "FOR", "PARTICIPANT", "ACCEPTED", "Test Debate"));

        assertThat(assigned.user().userId()).isEqualTo(20);
        assertThat(assigned.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(assigned.side()).isEqualTo("FOR");
        assertThat(assigned.role()).isEqualTo("MODERATOR");
        assertThat(assigned.status()).isEqualTo("ACCEPTED");
        assertThat(removed.side()).isEqualTo("FOR");
        assertThat(removed.role()).isEqualTo("PARTICIPANT");
        assertThat(removed.status()).isEqualTo("ACCEPTED");
    }

}
