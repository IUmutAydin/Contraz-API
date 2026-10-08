package com.founder.debateservice.dto.response.debate;

import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

@Builder
public record ParticipantContextResponse(
        @Schema(description = "Participant status of the authenticated user", example = "ACCEPTED")
        ParticipantStatus status,
        @Schema(description = "Participant role of the authenticated user", example = "PARTICIPANT")
        ParticipantRole role,
        @Schema(description = "Participant side of the authenticated user", example = "OBSERVER")
        ParticipantSide side
) {
}
