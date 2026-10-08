package com.founder.debateservice.kafka.consumer.social;

import com.founder.debateservice.kafka.inbound.social.UserBlockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserFollowedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnblockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnfollowedEvent;
import com.founder.debateservice.service.document.SocialRelationDocumentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@KafkaListener(topics = "social.events", groupId = "debate-social-sync", concurrency = "1")
public class SocialEventConsumer {

    private final SocialRelationDocumentService socialRelationDocumentService;

    @KafkaHandler
    public void handleUserFollowed(UserFollowedEvent event) {
        socialRelationDocumentService.syncFollow(event);
    }

    @KafkaHandler
    public void handleUserUnfollowed(UserUnfollowedEvent event) {
        socialRelationDocumentService.syncUnfollow(event);
    }

    @KafkaHandler
    public void handleUserBlocked(UserBlockedEvent event) {
        socialRelationDocumentService.syncBlock(event);
    }

    @KafkaHandler
    public void handleUserUnblocked(UserUnblockedEvent event) {
        socialRelationDocumentService.syncUnblock(event);
    }

    @KafkaHandler(isDefault = true)
    public void unknown(Object event) {
        log.warn("Unknown social event received: {}", event.getClass().getName());
    }
}
