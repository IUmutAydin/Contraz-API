package com.founder.debateservice.unit.kafka.consumer.social;

import com.founder.debateservice.kafka.consumer.social.SocialEventConsumer;
import com.founder.debateservice.kafka.inbound.social.UserFollowedEvent;
import com.founder.debateservice.service.document.SocialRelationDocumentService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class SocialEventConsumerTest {

    @Mock
    private SocialRelationDocumentService socialRelationDocumentService;

    @InjectMocks
    private SocialEventConsumer consumer;

    @Test
    void handleUserFollowed_delegatesToSocialRelationService() {
        var event = new UserFollowedEvent(1, 2, Instant.now(),
                "First", "Last", "user", "picture");

        consumer.handleUserFollowed(event);

        verify(socialRelationDocumentService).syncFollow(event);
    }

    @Test
    void unknown_event_doesNotInteractWithSocialRelationService() {
        consumer.unknown("some-unknown-event");

        verifyNoInteractions(socialRelationDocumentService);
    }
}
