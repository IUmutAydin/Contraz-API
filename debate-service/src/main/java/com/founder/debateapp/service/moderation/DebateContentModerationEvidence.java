package com.founder.debateapp.service.moderation;

import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;

import java.util.List;

public record DebateContentModerationEvidence(
        DebateDetailResponse debate,
        List<ChatMessageResponse> messages,
        List<ArgumentResponse> arguments
) {
}
