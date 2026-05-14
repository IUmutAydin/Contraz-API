package com.founder.debateapp.dto.request.debate;

import com.founder.debateapp.document.debate.ReactionType;
import jakarta.validation.constraints.NotNull;

public record ReactionRequest(
    @NotNull ReactionType type
) {}
