package com.founder.debateapp.integration.kafka;

import com.founder.debateapp.config.KafkaBaseIT;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.event.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class DebateCacheConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";
    private static final String LIVE_KEY_PREFIX = "debate:live:";
    private static final String LIVE_IDS_KEY = "debate:live:ids";
    private static final String VOTES_KEY_PREFIX = "debate:votes:";
    private static final String PARTICIPANT_KEY_PREFIX = "debate:participant:";
    private static final String PARTICIPANT_IDS_KEY_PREFIX = "debate:participants:";

    @Test
    void debateStarted_shouldCacheLiveDebate() {
        var doc = DebateSessionDocument.builder()
                .debateId(100)
                .title("Live Debate")
                .status("DRAFT")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .durationMinutes(60)
                .creator(UserEmbed.builder().userId(1).firstName("John").lastName("Doe").userName("johndoe").build())
                .tags(List.of())
                .deleted(false)
                .build();
        mongoTemplate.save(doc);

        var event = new DebateStartedEvent(100, "Live Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 1, Instant.now(), "LIVE", Instant.now());
        kafkaTemplate.send(TOPIC, "100", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Boolean hasKey = redisTemplate.hasKey(LIVE_KEY_PREFIX + "100");
            assertThat(hasKey).isTrue();

            Map<Object, Object> cached = redisTemplate.opsForHash().entries(LIVE_KEY_PREFIX + "100");
            assertThat(cached).isNotEmpty();
            assertThat(cached.get("title").toString()).isEqualTo("Live Debate");
        });
    }

    @Test
    void voteCast_shouldIncrementVoteCount() {
        var event = new VoteCastEvent(1, 200, 10, "FOR", null);
        kafkaTemplate.send(TOPIC, "200", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + "200");
            assertThat(votes).isNotEmpty();
            assertThat(votes.get("FOR").toString()).isEqualTo("1");
        });
    }

    @Test
    void voteCast_withPreviousSide_shouldDecrementOldAndIncrementNew() {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "300", "FOR", 5);
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "300", "AGAINST", 2);

        var event = new VoteCastEvent(2, 300, 10, "AGAINST", "FOR");
        kafkaTemplate.send(TOPIC, "300", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + "300");
            assertThat(votes.get("FOR").toString()).isEqualTo("4");
            assertThat(votes.get("AGAINST").toString()).isEqualTo("3");
        });
    }

    @Test
    void participantJoined_shouldCacheParticipant() {
        var event = new ParticipantJoinedEvent(1, 400, 50, "Jane", "Doe", "janedoe",
                "FOR", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "400", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> cached = redisTemplate.opsForHash().entries(
                    PARTICIPANT_KEY_PREFIX + "400:50");
            assertThat(cached).isNotEmpty();
            assertThat(cached.get("side").toString()).isEqualTo("FOR");
            assertThat(cached.get("status").toString()).isEqualTo("ACCEPTED");
        });
    }

    @Test
    void participantLeft_shouldRemoveParticipantCache() {
        redisTemplate.opsForHash().putAll(PARTICIPANT_KEY_PREFIX + "500:60",
                Map.of("side", "FOR", "role", "PARTICIPANT", "status", "ACCEPTED"));
        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + "500", "60", System.currentTimeMillis());

        var event = new ParticipantLeftEvent(5, 500, 60, "LEFT");
        kafkaTemplate.send(TOPIC, "500", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Boolean hasKey = redisTemplate.hasKey(PARTICIPANT_KEY_PREFIX + "500:60");
            assertThat(hasKey).isFalse();
        });
    }

    @Test
    void participantSideChanged_shouldUpdateSideInCache() {
        redisTemplate.opsForHash().putAll(PARTICIPANT_KEY_PREFIX + "600:70",
                Map.of("side", "OBSERVER", "role", "PARTICIPANT", "status", "ACCEPTED"));

        var event = new ParticipantSideChangedEvent(10, 600, 70, "FOR");
        kafkaTemplate.send(TOPIC, "600", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Object side = redisTemplate.opsForHash().get(PARTICIPANT_KEY_PREFIX + "600:70", "side");
            assertThat(side).isNotNull();
            assertThat(side.toString()).isEqualTo("FOR");
        });
    }

    @Test
    void debateCompleted_shouldInvalidateCache() {
        redisTemplate.opsForHash().putAll(LIVE_KEY_PREFIX + "700",
                Map.of("id", "700", "title", "Test", "status", "LIVE"));
        redisTemplate.opsForSet().add(LIVE_IDS_KEY, "700");

        var event = new DebateCompletedEvent(700, "COMPLETED", Instant.now());
        kafkaTemplate.send(TOPIC, "700", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Boolean hasKey = redisTemplate.hasKey(LIVE_KEY_PREFIX + "700");
            assertThat(hasKey).isFalse();
        });
    }

    @Test
    void debateCancelled_shouldInvalidateCache() {
        redisTemplate.opsForHash().putAll(LIVE_KEY_PREFIX + "800",
                Map.of("id", "800", "title", "Test", "status", "LIVE"));
        redisTemplate.opsForSet().add(LIVE_IDS_KEY, "800");

        var event = new DebateCancelledEvent(800, "CANCELLED");
        kafkaTemplate.send(TOPIC, "800", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Boolean hasKey = redisTemplate.hasKey(LIVE_KEY_PREFIX + "800");
            assertThat(hasKey).isFalse();
        });
    }

    @Test
    void participantKicked_shouldRemoveParticipantCache() {
        redisTemplate.opsForHash().putAll(PARTICIPANT_KEY_PREFIX + "900:80",
                Map.of("side", "FOR", "role", "PARTICIPANT", "status", "ACCEPTED"));
        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + "900", "80", System.currentTimeMillis());

        var event = new ParticipantKickedEvent(15, 900, 80, "Tom", "Jones", "tomj", "FOR", "PARTICIPANT", "KICKED");
        kafkaTemplate.send(TOPIC, "900", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Boolean hasKey = redisTemplate.hasKey(PARTICIPANT_KEY_PREFIX + "900:80");
            assertThat(hasKey).isFalse();
        });
    }

    @Test
    void voteOpened_shouldCacheVoteStatusOpen() {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1000", "FOR", 3);
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1000", "AGAINST", 1);

        var event = new VoteOpenedEvent(1000, "OPEN");
        kafkaTemplate.send(TOPIC, "1000", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + "1000");
            assertThat(votes).isNotEmpty();
            assertThat(votes.get("VOTE_STATUS")).isNotNull();
            assertThat(votes.get("VOTE_STATUS").toString()).isEqualTo("OPEN");
            assertThat(votes.get("FOR").toString()).isEqualTo("3");
        });
    }

    @Test
    void voteClosed_shouldCacheVoteStatusClosed() {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1100", "FOR", 5);
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1100", "AGAINST", 2);
        redisTemplate.opsForHash().put(VOTES_KEY_PREFIX + "1100", "VOTE_STATUS", "OPEN");

        var event = new VoteClosedEvent(1100, "CLOSED");
        kafkaTemplate.send(TOPIC, "1100", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + "1100");
            assertThat(votes).isNotEmpty();
            assertThat(votes.get("VOTE_STATUS")).isNotNull();
            assertThat(votes.get("VOTE_STATUS").toString()).isEqualTo("CLOSED");
            assertThat(votes.get("FOR").toString()).isEqualTo("5");
        });
    }
}
