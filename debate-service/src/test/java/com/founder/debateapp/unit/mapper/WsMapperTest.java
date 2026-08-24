package com.founder.debateapp.unit.mapper;

import com.founder.debateapp.event.ParticipantJoinRequestedEvent;
import com.founder.debateapp.event.ParticipantJoinedEvent;
import com.founder.debateapp.mapper.WsMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class WsMapperTest {

    private final WsMapper mapper = Mappers.getMapper(WsMapper.class);

    @Test
    void toParticipantResponse_enrichedEvent_shouldMapProfilePictureId() {
        var event = new ParticipantJoinedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "FOR", "PARTICIPANT", "ACCEPTED");

        var response = mapper.toParticipantResponse(event);

        assertThat(response.user().profilePictureId()).isEqualTo("picture-20");
    }

    @Test
    void toNotification_enrichedEvent_shouldMapProfilePictureId() {
        var event = new ParticipantJoinRequestedEvent(
                1, 10, 20, "Jane", "Doe", "janedoe", "picture-20",
                "OBSERVER", "PARTICIPANT", "JOIN_REQUESTED", List.of(10), "Test Debate");

        var notification = mapper.toNotification(event);

        assertThat(notification.profilePictureId()).isEqualTo("picture-20");
    }
}
