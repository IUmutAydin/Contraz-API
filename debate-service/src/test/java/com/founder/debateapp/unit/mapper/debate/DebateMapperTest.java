package com.founder.debateapp.unit.mapper.debate;

import com.founder.debateapp.entity.debate.DebateParticipant;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.mapper.debate.DebateMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.assertj.core.api.Assertions.assertThat;

class DebateMapperTest {

    private final DebateMapper mapper = Mappers.getMapper(DebateMapper.class);

    @Test
    void toParticipantContextResponse_participantWithPassiveStatus_shouldMapStatusRoleAndSide() {
        var participant = DebateParticipant.builder()
                .status(ParticipantStatus.LEFT)
                .role(ParticipantRole.PARTICIPANT)
                .side(ParticipantSide.OBSERVER)
                .build();

        var result = mapper.toParticipantContextResponse(participant);

        assertThat(result.status()).isEqualTo(ParticipantStatus.LEFT);
        assertThat(result.role()).isEqualTo(ParticipantRole.PARTICIPANT);
        assertThat(result.side()).isEqualTo(ParticipantSide.OBSERVER);
    }
}
