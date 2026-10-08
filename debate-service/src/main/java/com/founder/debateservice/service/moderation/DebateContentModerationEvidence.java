package com.founder.debateservice.service.moderation;

import com.founder.debateservice.dto.response.debate.ArgumentResponse;
import com.founder.debateservice.dto.response.debate.ChatMessageResponse;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;

import java.util.List;

public record DebateContentModerationEvidence(
        DebateDetailResponse debate,
        List<ChatMessageResponse> messages,
        List<ArgumentResponse> arguments
) {
}
