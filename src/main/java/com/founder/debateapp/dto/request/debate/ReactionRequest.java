package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.entity.debate.ReactionType;
import jakarta.validation.constraints.NotNull;

public record ReactionRequest(
    @NotNull ReactionType type
) {}
