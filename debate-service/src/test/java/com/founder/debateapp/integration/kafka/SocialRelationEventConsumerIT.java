package com.founder.debateapp.integration.kafka;

import com.founder.debateapp.config.KafkaBaseIT;
import com.founder.debateapp.document.social.BlockRelationDocument;
import com.founder.debateapp.document.social.FollowRelationDocument;
import com.founder.debateapp.kafka.inbound.UserBlockedEvent;
import com.founder.debateapp.kafka.inbound.UserFollowedEvent;
import com.founder.debateapp.kafka.inbound.UserUnblockedEvent;
import com.founder.debateapp.kafka.inbound.UserUnfollowedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.util.UUID;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class SocialRelationEventConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "user.events";

    @Test
    void followAndUnfollow_shouldDeleteProjectionAndBeIdempotent() {
        var followId = UUID.randomUUID();
        var unfollowId = UUID.randomUUID();
        kafkaTemplate.send(TOPIC, "1:2", new UserFollowedEvent(followId, 1, 2, Instant.now()));
        kafkaTemplate.send(TOPIC, "1:2", new UserUnfollowedEvent(unfollowId, 1, 2, Instant.now()));
        kafkaTemplate.send(TOPIC, "1:2", new UserUnfollowedEvent(unfollowId, 1, 2, Instant.now()));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var document = mongoTemplate.findOne(
                    new Query(Criteria.where("sourceUserId").is(1).and("targetUserId").is(2)),
                    FollowRelationDocument.class);
            assertThat(document).isNull();
            assertThat(mongoTemplate.count(new Query(), FollowRelationDocument.class)).isZero();
        });
    }

    @Test
    void blockAndUnblock_shouldDeleteProjection() {
        var blockId = UUID.randomUUID();
        var unblockId = UUID.randomUUID();
        kafkaTemplate.send(TOPIC, "1:2", new UserBlockedEvent(blockId, 1, 2, Instant.now()));
        kafkaTemplate.send(TOPIC, "1:2", new UserUnblockedEvent(unblockId, 1, 2, Instant.now()));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var document = mongoTemplate.findOne(
                    new Query(Criteria.where("sourceUserId").is(1).and("targetUserId").is(2)),
                    BlockRelationDocument.class);
            assertThat(document).isNull();
            assertThat(mongoTemplate.count(new Query(), BlockRelationDocument.class)).isZero();
        });
    }
}
