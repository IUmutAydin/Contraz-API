package com.founder.debateservice.integration.kafka.debate;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.event.debate.DebateCancelledEvent;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantKickedEvent;
import com.founder.debateservice.event.participant.ParticipantLeftEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.vote.VoteCastEvent;
import com.founder.debateservice.event.vote.VoteClosedEvent;
import com.founder.debateservice.event.vote.VoteOpenedEvent;
import com.founder.debateservice.event.vote.MvpVoteCastEvent;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.repository.redis.LiveParticipantRedisRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

class DebateCacheConsumerIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";
    private static final String VOTES_KEY_PREFIX = "debate:votes:";
    private static final String MVP_VOTES_KEY_PREFIX = "debate:mvp-votes:";
    private static final String PARTICIPANT_IDS_KEY_PREFIX = "debate:participants:";

    @Autowired
    private LiveDebateRedisRepository liveDebateRedisRepository;

    @Autowired
    private LiveParticipantRedisRepository participantRedisRepository;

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

        var event = new DebateStartedEvent(100, "Live Debate", "ONE_VS_ONE", "PUBLIC", List.of(), 1, Instant.now(), "LIVE", Instant.now(), List.of());
        kafkaTemplate.send(TOPIC, "100", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = liveDebateRedisRepository.findById(100);
            assertThat(cached).isPresent();
            assertThat(cached.get().getTitle()).isEqualTo("Live Debate");
            assertThat(cached.get().getStatus()).isEqualTo("LIVE");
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
    void mvpVoteCast_shouldIncrementCandidateCount() {
        var event = new MvpVoteCastEvent(3, 1200, 10, 20, null);
        kafkaTemplate.send(TOPIC, "1200", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(MVP_VOTES_KEY_PREFIX + "1200");
            assertThat(votes).isNotEmpty();
            assertThat(votes.get("20").toString()).isEqualTo("1");
        });
    }

    @Test
    void mvpVoteCast_withPreviousCandidate_shouldDecrementOldAndIncrementNew() {
        redisTemplate.opsForHash().increment(MVP_VOTES_KEY_PREFIX + "1300", "20", 5);
        redisTemplate.opsForHash().increment(MVP_VOTES_KEY_PREFIX + "1300", "30", 2);

        var event = new MvpVoteCastEvent(4, 1300, 10, 30, 20);
        kafkaTemplate.send(TOPIC, "1300", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(MVP_VOTES_KEY_PREFIX + "1300");
            assertThat(votes.get("20").toString()).isEqualTo("4");
            assertThat(votes.get("30").toString()).isEqualTo("3");
        });
    }

    @Test
    void participantJoined_shouldCacheParticipant() {
        var event = new ParticipantJoinedEvent(1, 400, 50, "Jane", "Doe", "janedoe",
                "picture-50", "FOR", "PARTICIPANT", "ACCEPTED");
        kafkaTemplate.send(TOPIC, "400", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = participantRedisRepository.findById("400:50");
            assertThat(cached).isPresent();
            assertThat(cached.get().getSide()).isEqualTo("FOR");
            assertThat(cached.get().getStatus()).isEqualTo("ACCEPTED");
        });
    }

    @Test
    void participantLeft_shouldRemoveParticipantCache() {
        participantRedisRepository.save(LiveParticipantDocument.builder()
                .id("500:60")
                .debateId(500)
                .userId(60)
                .side("FOR")
                .role("PARTICIPANT")
                .status("ACCEPTED")
                .build());
        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + "500", "60", System.currentTimeMillis());

        var event = new ParticipantLeftEvent(5, 500, 60, "Jane", "Doe", "janedoe", "picture-60",
                "OBSERVER", "PARTICIPANT", "LEFT");
        kafkaTemplate.send(TOPIC, "500", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = participantRedisRepository.findById("500:60");
            assertThat(cached).isEmpty();
        });
    }

    @Test
    void participantSideChanged_shouldUpdateSideInCache() {
        participantRedisRepository.save(LiveParticipantDocument.builder()
                .id("600:70")
                .debateId(600)
                .userId(70)
                .side("OBSERVER")
                .role("PARTICIPANT")
                .status("ACCEPTED")
                .build());

        var event = new ParticipantSideChangedEvent(10, 600, 70, "Jane", "Doe", "janedoe", "picture-70",
                "OBSERVER", "FOR", "PARTICIPANT", "ACCEPTED", "Cache Debate");
        kafkaTemplate.send(TOPIC, "600", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = participantRedisRepository.findById("600:70");
            assertThat(cached).isPresent();
            assertThat(cached.get().getSide()).isEqualTo("FOR");
            assertThat(cached.get().getRole()).isEqualTo("PARTICIPANT");
            assertThat(cached.get().getStatus()).isEqualTo("ACCEPTED");
        });
    }

    @Test
    void participantSideChanged_cacheMiss_shouldCreateCompleteDocument() {
        var event = new ParticipantSideChangedEvent(11, 601, 71, "Jane", "Doe", "janedoe", "picture-71",
                "OBSERVER", "AGAINST", "MODERATOR", "ACCEPTED", "Cache Debate");

        kafkaTemplate.send(TOPIC, "601", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = participantRedisRepository.findById("601:71");
            assertThat(cached).isPresent();
            assertThat(cached.get().getSide()).isEqualTo("AGAINST");
            assertThat(cached.get().getRole()).isEqualTo("MODERATOR");
            assertThat(cached.get().getStatus()).isEqualTo("ACCEPTED");
        });
    }

    @Test
    void debateCompleted_shouldInvalidateCache() {
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(700)
                .title("Test")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags(List.of())
                .creatorId(1)
                .createdAt(Instant.now())
                .build());

        var event = new DebateCompletedEvent(700, "COMPLETED", Instant.now(), "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, "700", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = liveDebateRedisRepository.findById(700);
            assertThat(cached).isEmpty();
        });
    }

    @Test
    void debateCancelled_shouldInvalidateCache() {
        liveDebateRedisRepository.save(LiveDebateDocument.builder()
                .id(800)
                .title("Test")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .tags(List.of())
                .creatorId(1)
                .createdAt(Instant.now())
                .build());

        var event = new DebateCancelledEvent(800, "CANCELLED", "Test", "ONE_VS_ONE", "PUBLIC", List.of(1));
        kafkaTemplate.send(TOPIC, "800", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = liveDebateRedisRepository.findById(800);
            assertThat(cached).isEmpty();
        });
    }

    @Test
    void participantKicked_shouldRemoveParticipantCache() {
        participantRedisRepository.save(LiveParticipantDocument.builder()
                .id("900:80")
                .debateId(900)
                .userId(80)
                .side("FOR")
                .role("PARTICIPANT")
                .status("ACCEPTED")
                .build());
        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + "900", "80", System.currentTimeMillis());

        var event = new ParticipantKickedEvent(15, 900, 80, "Tom", "Jones", "tomj", "picture-80",
                "FOR", "PARTICIPANT", "KICKED", "Cache Debate");
        kafkaTemplate.send(TOPIC, "900", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var cached = participantRedisRepository.findById("900:80");
            assertThat(cached).isEmpty();
        });
    }

    @Test
    void voteOpened_shouldCacheVoteStatusOpen() {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1000", "FOR", 3);
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1000", "AGAINST", 1);

        var event = new VoteOpenedEvent(1000, "OPEN", null);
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
    void voteClosed_shouldCacheVoteStatusCompleted() {
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1100", "FOR", 5);
        redisTemplate.opsForHash().increment(VOTES_KEY_PREFIX + "1100", "AGAINST", 2);
        redisTemplate.opsForHash().put(VOTES_KEY_PREFIX + "1100", "VOTE_STATUS", "OPEN");

        var event = new VoteClosedEvent(1100, "COMPLETED");
        kafkaTemplate.send(TOPIC, "1100", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + "1100");
            assertThat(votes).isNotEmpty();
            assertThat(votes.get("VOTE_STATUS")).isNotNull();
            assertThat(votes.get("VOTE_STATUS").toString()).isEqualTo("COMPLETED");
            assertThat(votes.get("FOR").toString()).isEqualTo("5");
        });
    }
}
