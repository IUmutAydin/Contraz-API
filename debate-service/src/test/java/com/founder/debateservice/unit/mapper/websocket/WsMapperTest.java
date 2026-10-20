package com.founder.debateservice.unit.mapper.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.mapper.websocket.WsMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class WsMapperTest {

    private final WsMapper mapper = Mappers.getMapper(WsMapper.class);

    @Test
    void toParticipantResponse_enrichedEvent_shouldMapProfilePictureId() throws Exception {
        var event = new ParticipantJoinedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "FOR", "PARTICIPANT", "ACCEPTED");

        var response = mapper.toParticipantResponse(event);

        assertThat(response.user().profilePictureId()).isEqualTo("picture-20");
        assertThat(new ObjectMapper().writeValueAsString(response)).doesNotContain("\"previousSide\"");
    }

    @Test
    void toParticipantResponse_observerTransition_shouldPreserveBothSidesAndParticipantShape() throws Exception {
        var event = new ParticipantSideChangedEvent(1, 10, 20, "OBSERVER", "AGAINST", "Test Debate");

        var payload = mapper.toParticipantResponse(event);

        assertThat(payload.id()).isEqualTo(1);
        assertThat(payload.user().userId()).isEqualTo(20);
        assertThat(payload.previousSide()).isEqualTo("OBSERVER");
        assertThat(payload.side()).isEqualTo("AGAINST");
        assertThat(payload.role()).isNull();
        assertThat(payload.status()).isNull();
        assertThat(new ObjectMapper().writeValueAsString(payload)).contains("\"previousSide\":\"OBSERVER\"");
    }

}
