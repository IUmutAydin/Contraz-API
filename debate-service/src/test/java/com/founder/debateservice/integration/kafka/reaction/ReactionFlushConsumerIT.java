package com.founder.debateservice.integration.kafka.reaction;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class ReactionFlushConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";
    private static final String COUNTS_KEY = "debate:reactions:";
    private static final String USER_KEY = "debate:reaction:user:";
    private static final String PENDING_KEY = "debate:reactions:pending:";
    private static final String USERS_KEY = "debate:reaction:users:";

    private void seedReactionKeys(Integer debateId, Integer userId) {
        redisTemplate.opsForHash().increment(COUNTS_KEY + debateId, "arg1:LIKE", 1);
        redisTemplate.opsForHash().put(USER_KEY + debateId + ":" + userId, "arg1", "LIKE");
        redisTemplate.opsForSet().add(USERS_KEY + debateId, userId.toString());
        redisTemplate.opsForList().rightPush(PENDING_KEY + debateId, """
                {"operation":"ADD","argumentId":"arg1","userId":%d,"type":"LIKE","createdAt":"2025-01-01T00:00:00Z"}""".formatted(userId));
    }

    @Test
    void debateCompleted_shouldDeleteReactionKeys() {
        seedReactionKeys(100, 50);

        var event = new DebateCompletedEvent(100, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, "100", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            assertThat(redisTemplate.hasKey(COUNTS_KEY + "100")).isFalse();
            assertThat(redisTemplate.hasKey(USER_KEY + "100:50")).isFalse();
            assertThat(redisTemplate.hasKey(PENDING_KEY + "100")).isFalse();
            assertThat(redisTemplate.hasKey(USERS_KEY + "100")).isFalse();
        });
    }

    @Test
    void debateCancelled_shouldDeleteReactionKeys() {
        seedReactionKeys(200, 60);

        var event = new DebateCancelledEvent(200, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, "200", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            assertThat(redisTemplate.hasKey(COUNTS_KEY + "200")).isFalse();
            assertThat(redisTemplate.hasKey(USER_KEY + "200:60")).isFalse();
            assertThat(redisTemplate.hasKey(PENDING_KEY + "200")).isFalse();
            assertThat(redisTemplate.hasKey(USERS_KEY + "200")).isFalse();
        });
    }
}
