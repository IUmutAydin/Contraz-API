package com.founder.debateservice.integration.kafka.reaction;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.document.debate.DebateReactionDocument;
import com.founder.debateservice.document.debate.embed.SessionEmbed;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class ReactionFlushConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";
    private static final String STATE_KEY = "debate:reaction:state:";
    private static final String COUNTS_KEY = "debate:reactions:";
    private static final String SEALED_KEY = "debate:reactions:sealed:";

    private static final Integer COMPLETED_ID = 100;
    private static final Integer CANCELLED_ID = 200;
    private static final Integer DUPLICATE_ID = 300;
    private static final Integer TYPE_CHANGE_ID = 400;

    @BeforeEach
    void cleanReactionKeys() {
        for (Integer debateId : List.of(COMPLETED_ID, CANCELLED_ID, DUPLICATE_ID, TYPE_CHANGE_ID)) {
            redisTemplate.delete(List.of(
                    STATE_KEY + debateId,
                    COUNTS_KEY + debateId,
                    SEALED_KEY + debateId));
        }
    }

    private void seedState(Integer debateId, String argumentId, Integer userId, String type, Instant createdAt) {
        redisTemplate.opsForHash().put(STATE_KEY + debateId,
                argumentId + ":" + userId, type + "|" + createdAt.toEpochMilli());
        redisTemplate.opsForHash().increment(COUNTS_KEY + debateId, argumentId + ":" + type, 1);
    }

    private DebateReactionDocument seedReaction(Integer debateId, String argumentId, Integer userId,
                                                String type, Instant createdAt) {
        return mongoTemplate.save(DebateReactionDocument.builder()
                .argumentId(argumentId)
                .session(SessionEmbed.builder().debateId(debateId).build())
                .user(UserEmbed.builder().userId(userId).firstName("Seed").build())
                .type(type)
                .createdAt(createdAt)
                .build());
    }

    private Query reactionQuery(Integer debateId, String argumentId, Integer userId) {
        return Query.query(Criteria.where("session.debateId").is(debateId)
                .and("argumentId").is(argumentId)
                .and("user.userId").is(userId));
    }

    @Test
    void debateCompleted_shouldInsertDesiredAndDeleteStaleRows() {
        var createdAt = Instant.now().minusSeconds(120).truncatedTo(ChronoUnit.MILLIS);
        seedState(COMPLETED_ID, "arg1", 50, "FIRE", createdAt);
        seedReaction(COMPLETED_ID, "arg2", 60, "HEART", Instant.now().minusSeconds(300));

        kafkaTemplate.send(TOPIC, String.valueOf(COMPLETED_ID), new DebateCompletedEvent(
                COMPLETED_ID, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1)));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var inserted = mongoTemplate.findOne(
                    reactionQuery(COMPLETED_ID, "arg1", 50), DebateReactionDocument.class);
            assertThat(inserted).isNotNull();
            assertThat(inserted.getType()).isEqualTo("FIRE");
            assertThat(inserted.getCreatedAt()).isEqualTo(createdAt);
            assertThat(inserted.getUser().getUserId()).isEqualTo(50);
            assertThat(inserted.getSession().getDebateId()).isEqualTo(COMPLETED_ID);

            assertThat(mongoTemplate.findOne(
                    reactionQuery(COMPLETED_ID, "arg2", 60), DebateReactionDocument.class)).isNull();
        });

        assertThat(redisTemplate.hasKey(STATE_KEY + COMPLETED_ID)).isFalse();
        assertThat(redisTemplate.hasKey(COUNTS_KEY + COMPLETED_ID)).isFalse();
        assertThat(redisTemplate.hasKey(SEALED_KEY + COMPLETED_ID)).isTrue();
    }

    @Test
    void debateCancelled_shouldReconcileStateAndKeepSeal() {
        var createdAt = Instant.now().minusSeconds(90).truncatedTo(ChronoUnit.MILLIS);
        seedState(CANCELLED_ID, "arg1", 70, "CLAP", createdAt);

        kafkaTemplate.send(TOPIC, String.valueOf(CANCELLED_ID), new DebateCancelledEvent(
                CANCELLED_ID, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(1)));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var inserted = mongoTemplate.findOne(
                    reactionQuery(CANCELLED_ID, "arg1", 70), DebateReactionDocument.class);
            assertThat(inserted).isNotNull();
            assertThat(inserted.getType()).isEqualTo("CLAP");
            assertThat(inserted.getCreatedAt()).isEqualTo(createdAt);
        });

        assertThat(redisTemplate.hasKey(STATE_KEY + CANCELLED_ID)).isFalse();
        assertThat(redisTemplate.hasKey(SEALED_KEY + CANCELLED_ID)).isTrue();
    }

    @Test
    void debateCompleted_typeChanged_shouldSetTypeAndPreserveCreatedAt() {
        var mongoCreatedAt = Instant.now().minusSeconds(600).truncatedTo(ChronoUnit.MILLIS);
        seedState(TYPE_CHANGE_ID, "arg1", 80, "HEART", Instant.now().minusSeconds(10));
        seedReaction(TYPE_CHANGE_ID, "arg1", 80, "FIRE", mongoCreatedAt);

        kafkaTemplate.send(TOPIC, String.valueOf(TYPE_CHANGE_ID), new DebateCompletedEvent(
                TYPE_CHANGE_ID, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1)));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var updated = mongoTemplate.findOne(
                    reactionQuery(TYPE_CHANGE_ID, "arg1", 80), DebateReactionDocument.class);
            assertThat(updated).isNotNull();
            assertThat(updated.getType()).isEqualTo("HEART");
            assertThat(updated.getCreatedAt()).isEqualTo(mongoCreatedAt);
            assertThat(updated.getUser().getFirstName()).isEqualTo("Seed");
        });
    }

    @Test
    void debateCompleted_duplicateEvent_shouldNotChangeMongoState() {
        var createdAt = Instant.now().minusSeconds(120).truncatedTo(ChronoUnit.MILLIS);
        seedState(DUPLICATE_ID, "arg1", 50, "FIRE", createdAt);
        seedReaction(DUPLICATE_ID, "arg2", 60, "HEART", Instant.now().minusSeconds(300));

        var event = new DebateCompletedEvent(
                DUPLICATE_ID, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, String.valueOf(DUPLICATE_ID), event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            assertThat(redisTemplate.hasKey(STATE_KEY + DUPLICATE_ID)).isFalse();
            assertThat(mongoTemplate.findOne(
                    reactionQuery(DUPLICATE_ID, "arg1", 50), DebateReactionDocument.class)).isNotNull();
        });

        var flushedAt = mongoTemplate.findOne(
                reactionQuery(DUPLICATE_ID, "arg1", 50), DebateReactionDocument.class).getCreatedAt();

        kafkaTemplate.send(TOPIC, String.valueOf(DUPLICATE_ID), event);

        await().during(2, SECONDS).atMost(20, SECONDS).untilAsserted(() -> {
            assertThat(mongoTemplate.count(Query.query(
                    Criteria.where("session.debateId").is(DUPLICATE_ID)), DebateReactionDocument.class))
                    .isEqualTo(1);
            var row = mongoTemplate.findOne(
                    reactionQuery(DUPLICATE_ID, "arg1", 50), DebateReactionDocument.class);
            assertThat(row).isNotNull();
            assertThat(row.getCreatedAt()).isEqualTo(flushedAt);
            assertThat(row.getType()).isEqualTo("FIRE");
            assertThat(mongoTemplate.findOne(
                    reactionQuery(DUPLICATE_ID, "arg2", 60), DebateReactionDocument.class)).isNull();
            assertThat(redisTemplate.hasKey(SEALED_KEY + DUPLICATE_ID)).isTrue();
        });
    }
}
