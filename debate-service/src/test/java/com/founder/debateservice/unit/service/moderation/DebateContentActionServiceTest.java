package com.founder.debateservice.unit.service.moderation;

import com.founder.debateservice.entity.moderation.ModerationTargetType;
import com.founder.debateservice.exception.error.moderation.ModerationException;
import com.founder.debateservice.kafka.inbound.moderation.DebateContentRemovalRequestedEvent;
import com.founder.debateservice.service.core.debate.DebateService;
import com.founder.debateservice.service.document.ArgumentService;
import com.founder.debateservice.service.document.ChatService;
import com.founder.debateservice.service.moderation.DebateContentActionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class DebateContentActionServiceTest {

    @Mock
    private DebateService debateService;
    @Mock
    private ChatService chatService;
    @Mock
    private ArgumentService argumentService;

    @InjectMocks
    private DebateContentActionService contentActionService;

    @Test
    void apply_debateActionDelegatesToDebateService() {
        contentActionService.apply(event(ModerationTargetType.DEBATE, "42"));

        verify(debateService).deleteByAdmin(42);
        verifyNoInteractions(chatService, argumentService);
    }

    @Test
    void apply_chatActionDelegatesToChatService() {
        contentActionService.apply(event(ModerationTargetType.CHAT, "42:message-1"));

        verify(chatService).deleteByAdmin(42, "message-1");
        verifyNoInteractions(debateService, argumentService);
    }

    @Test
    void apply_argumentActionDelegatesToArgumentService() {
        contentActionService.apply(event(ModerationTargetType.ARGUMENT, "42:argument-1"));

        verify(argumentService).deleteByAdmin(42, "argument-1");
        verifyNoInteractions(debateService, chatService);
    }

    @Test
    void apply_invalidTargetThrowsModerationException() {
        assertThatThrownBy(() ->
                contentActionService.apply(event(ModerationTargetType.CHAT, "invalid")))
                .isInstanceOf(ModerationException.class);

        verifyNoInteractions(debateService, chatService, argumentService);
    }

    private DebateContentRemovalRequestedEvent event(ModerationTargetType category, String targetId) {
        return new DebateContentRemovalRequestedEvent(
                20,
                10,
                category,
                targetId,
                7);
    }
}
