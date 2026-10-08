package com.founder.debateservice.unit.kafka.consumer.moderation;

import com.founder.debateservice.entity.moderation.ModerationTargetType;
import com.founder.debateservice.kafka.consumer.moderation.ModerationEventConsumer;
import com.founder.debateservice.kafka.inbound.moderation.DebateContentRemovalRequestedEvent;
import com.founder.debateservice.service.moderation.DebateContentActionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class ModerationEventConsumerTest {

    @Mock
    private DebateContentActionService contentActionService;

    @InjectMocks
    private ModerationEventConsumer consumer;

    @Test
    void handle_contentRemovalEvent_delegatesToContentActionService() {
        var event = new DebateContentRemovalRequestedEvent(
                11,
                41,
                ModerationTargetType.CHAT,
                "73:message-1",
                19);

        consumer.handle(event);

        verify(contentActionService).apply(event);
    }

    @Test
    void unknown_event_doesNotInteractWithContentActionService() {
        consumer.unknown("unknown-event");

        verifyNoInteractions(contentActionService);
    }
}
