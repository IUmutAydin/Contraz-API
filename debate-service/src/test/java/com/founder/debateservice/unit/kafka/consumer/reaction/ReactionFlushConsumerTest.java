package com.founder.debateservice.unit.kafka.consumer.reaction;

import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateDepletedEvent;
import com.founder.debateservice.kafka.consumer.reaction.ReactionFlushConsumer;
import com.founder.debateservice.service.sync.reaction.ReactionSyncProcessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReactionFlushConsumerTest {

    @Mock private ReactionSyncProcessor reactionSyncProcessor;

    @InjectMocks private ReactionFlushConsumer consumer;

    @Test
    void handleDebateCompleted_shouldCallFinalFlush() {
        var event = new DebateCompletedEvent(1, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));

        consumer.handleDebateCompleted(event);

        verify(reactionSyncProcessor).finalFlush(1);
    }

    @Test
    void handleDebateCancelled_shouldCallFinalFlush() {
        var event = new DebateCancelledEvent(1, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));

        consumer.handleDebateCancelled(event);

        verify(reactionSyncProcessor).finalFlush(1);
    }

    @Test
    void unknown_shouldIgnore() {
        consumer.unknown(new DebateCreatedEvent(1, "Title", "desc", 10, null,
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 2, null, 60, null, List.of()));

        verifyNoInteractions(reactionSyncProcessor);
    }

    @Test
    void handleDebateDepleted_shouldCallFinalFlush() {
        var event = new DebateDepletedEvent(1, "DEPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));

        consumer.handleDebateDepleted(event);

        verify(reactionSyncProcessor).finalFlush(1);
    }

}
