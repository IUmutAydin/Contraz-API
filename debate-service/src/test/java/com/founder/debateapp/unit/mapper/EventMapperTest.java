package com.founder.debateapp.unit.mapper;

import com.founder.debateapp.document.redis.CachedUserProfileDocument;
import com.founder.debateapp.entity.debate.Debate;
import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.mapper.EventMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class EventMapperTest {

    private final EventMapper mapper = Mappers.getMapper(EventMapper.class);

    @Test
    void toParticipantJoinedEvent_profileSnapshot_shouldMapProfileFields() {
        var participant = DebateParticipant.builder()
                .id(5)
                .debate(Debate.builder().id(10).build())
                .userId(20)
                .side(ParticipantSide.FOR)
                .role(ParticipantRole.PARTICIPANT)
                .status(ParticipantStatus.ACCEPTED)
                .build();
        var profile = CachedUserProfileDocument.builder()
                .userId(20)
                .firstName("Jane")
                .lastName("Doe")
                .username("janedoe")
                .profilePictureId("picture-20")
                .build();

        var event = mapper.toParticipantJoinedEvent(participant, profile);

        assertThat(event.participantId()).isEqualTo(5);
        assertThat(event.debateId()).isEqualTo(10);
        assertThat(event.userId()).isEqualTo(20);
        assertThat(event.firstName()).isEqualTo("Jane");
        assertThat(event.lastName()).isEqualTo("Doe");
        assertThat(event.userName()).isEqualTo("janedoe");
        assertThat(event.profilePictureId()).isEqualTo("picture-20");
        assertThat(event.side()).isEqualTo("FOR");
        assertThat(event.role()).isEqualTo("PARTICIPANT");
        assertThat(event.status()).isEqualTo("ACCEPTED");
    }
}
