package com.founder.debateapp.service.moderation;

import com.founder.debateapp.entity.moderation.ModerationTargetType;
import com.founder.debateapp.exception.error.moderation.ModerationException;
import com.founder.debateapp.kafka.inbound.moderation.DebateContentRemovalRequestedEvent;
import com.founder.debateapp.service.core.debate.DebateService;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.ChatService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import static com.founder.debateapp.exception.handler.BusinessErrorCodes.MODERATION_TARGET_INVALID;

@Service
@RequiredArgsConstructor
public class DebateContentActionService {

    private final DebateService debateService;
    private final ChatService chatService;
    private final ArgumentService argumentService;

    public void apply(DebateContentRemovalRequestedEvent event) {
        if (event.category() == ModerationTargetType.DEBATE) {
            if (event.targetId() == null || event.targetId().isBlank()) {
                throw new ModerationException(MODERATION_TARGET_INVALID);
            }
            try {
                debateService.deleteByAdmin(Integer.valueOf(event.targetId()));
            } catch (NumberFormatException exception) {
                throw new ModerationException(MODERATION_TARGET_INVALID, exception);
            }
            return;
        }

        if (event.category() != ModerationTargetType.CHAT
                && event.category() != ModerationTargetType.ARGUMENT) {
            return;
        }

        var separator = contentTargetIndex(event.targetId());
        if (separator <= 0 || separator == event.targetId().length() - 1) {
            throw new ModerationException(MODERATION_TARGET_INVALID);
        }

        try {
            var debateId = Integer.valueOf(event.targetId().substring(0, separator));
            var contentId = event.targetId().substring(separator + 1);
            if (event.category() == ModerationTargetType.CHAT) {
                chatService.deleteByAdmin(debateId, contentId);
                return;
            }
            argumentService.deleteByAdmin(debateId, contentId);
        } catch (NumberFormatException exception) {
            throw new ModerationException(MODERATION_TARGET_INVALID, exception);
        }
    }

    private int contentTargetIndex(String targetId) {
        return targetId == null ? -1 : targetId.indexOf(':');
    }
}
