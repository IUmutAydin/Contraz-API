package com.founder.debateservice.unit.mapper.debate;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.entity.debate.DebateParticipant;
import com.founder.debateservice.entity.debate.DebateOutcome;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.mapper.debate.DebateMapper;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.util.List;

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

    @Test
    void toVoteCountResponse_outcome_shouldMapPersistedCounts() {
        var outcome = DebateOutcome.builder()
                .forVotes(5)
                .againstVotes(3)
                .totalVotesCast(8)
                .build();

        var result = mapper.toVoteCountResponse(outcome);

        assertThat(result.forVotes()).isEqualTo(5);
        assertThat(result.againstVotes()).isEqualTo(3);
        assertThat(result.totalVotes()).isEqualTo(8);
    }

    @Test
    void toOutcome_shouldMapMvpResults() {
        var mvpResults = List.of(
                MvpVoteResult.builder().userId(20).voteCount(5).build());
        var outcome = DebateOutcome.builder().mvpVotes(mvpResults).build();

        var result = mapper.toOutcome(outcome);

        assertThat(result.mvpVotes()).hasSize(1);
        assertThat(result.mvpVotes().get(0).getUserId()).isEqualTo(20);
        assertThat(result.mvpVotes().get(0).getVoteCount()).isEqualTo(5);
    }

    @Test
    void toEntity_whenLimitFieldsMissing_shouldApplyDefaults() {
        var settings = new DebateCreateRequest.Settings(
                "Test Debate", null, DebateFormat.TEAM, DebateVisibility.PUBLIC, "tr", null, null, 60, null, List.of());

        var debate = mapper.toEntity(settings);

        assertThat(debate.getMaxParticipants()).isEqualTo(200);
        assertThat(debate.getMaxDebaters()).isEqualTo(20);
    }

    @Test
    void toEntity_whenLimitsProvided_shouldMapValues() {
        var settings = new DebateCreateRequest.Settings(
                "Test Debate", null, DebateFormat.TEAM, DebateVisibility.PUBLIC, "tr",
                50, 12, null, 60, null, List.of(), null);

        var debate = mapper.toEntity(settings);

        assertThat(debate.getMaxParticipants()).isEqualTo(50);
        assertThat(debate.getMaxDebaters()).isEqualTo(12);
    }

    @Test
    void toEntity_oneVsOne_withNullMaxDebaters_shouldUseDefault() {
        var settings = new DebateCreateRequest.Settings(
                "Test Debate", null, DebateFormat.ONE_VS_ONE, DebateVisibility.PUBLIC, "tr", 200, null, null, 60, null, List.of(), null);

        var debate = mapper.toEntity(settings);

        assertThat(debate.getFormat()).isEqualTo(DebateFormat.ONE_VS_ONE);
        assertThat(debate.getMaxParticipants()).isEqualTo(200);
        assertThat(debate.getMaxDebaters()).isEqualTo(20);
    }
}
