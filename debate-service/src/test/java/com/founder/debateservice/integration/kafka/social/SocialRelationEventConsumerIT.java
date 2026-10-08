package com.founder.debateservice.integration.kafka.social;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.document.social.BlockRelationDocument;
import com.founder.debateservice.document.social.FollowRelationDocument;
import com.founder.debateservice.kafka.inbound.social.UserBlockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserFollowedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnblockedEvent;
import com.founder.debateservice.kafka.inbound.social.UserUnfollowedEvent;
import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class SocialRelationEventConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "social.events";

    @Test
    void follow_shouldNotPersistTechnicalEventIdInProjection() {
        kafkaTemplate.send(TOPIC, "3:4", new UserFollowedEvent(3, 4, Instant.now(),
                "First", "Source", "source", "picture-3"));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var document = mongoTemplate.getCollection("social_follow_relations")
                    .find(new Document("sourceUserId", 3).append("targetUserId", 4))
                    .first();
            assertThat(document).isNotNull();
            assertThat(document).doesNotContainKey("eventId");
        });
    }

    @Test
    void followAndUnfollow_shouldDeleteProjectionAndBeIdempotent() {
        kafkaTemplate.send(TOPIC, "1:2", new UserFollowedEvent(1, 2, Instant.now(),
                "First", "Source", "source", "picture-1"));
        kafkaTemplate.send(TOPIC, "1:2", new UserUnfollowedEvent(1, 2, Instant.now(),
                "First", "Source", "source", "picture-1"));
        kafkaTemplate.send(TOPIC, "1:2", new UserUnfollowedEvent(1, 2, Instant.now(),
                "First", "Source", "source", "picture-1"));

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
        kafkaTemplate.send(TOPIC, "1:2", new UserBlockedEvent(1, 2, Instant.now(),
                "First", "Source", "source", "picture-1"));
        kafkaTemplate.send(TOPIC, "1:2", new UserUnblockedEvent(1, 2, Instant.now(),
                "First", "Source", "source", "picture-1"));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var document = mongoTemplate.findOne(
                    new Query(Criteria.where("sourceUserId").is(1).and("targetUserId").is(2)),
                    BlockRelationDocument.class);
            assertThat(document).isNull();
            assertThat(mongoTemplate.count(new Query(), BlockRelationDocument.class)).isZero();
        });
    }
}
