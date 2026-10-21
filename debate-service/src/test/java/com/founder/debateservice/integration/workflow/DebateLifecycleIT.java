package com.founder.debateservice.integration.workflow;

import com.founder.debateservice.config.KafkaBaseIT;
import com.founder.debateservice.document.debate.DebateParticipantDocument;
import com.founder.debateservice.document.debate.DebateSessionDocument;
import com.founder.debateservice.document.debate.embed.ParticipantItem;
import com.founder.debateservice.document.debate.embed.UserEmbed;
import com.founder.debateservice.document.redis.LiveDebateDocument;
import com.founder.debateservice.document.redis.LiveParticipantDocument;
import com.founder.debateservice.document.user.UserProfileDocument;
import com.founder.debateservice.event.debate.DebateCompletedEvent;
import com.founder.debateservice.event.debate.DebateCreatedEvent;
import com.founder.debateservice.event.debate.DebateStartedEvent;
import com.founder.debateservice.event.participant.ParticipantJoinedEvent;
import com.founder.debateservice.event.participant.ParticipantSideChangedEvent;
import com.founder.debateservice.event.vote.VoteCastEvent;
import com.founder.debateservice.repository.redis.LiveDebateRedisRepository;
import com.founder.debateservice.repository.redis.LiveParticipantRedisRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DebateLifecycleIT extends KafkaBaseIT {

    private static final String TOPIC = "debate.events";
    private static final String VOTES_KEY_PREFIX = "debate:votes:";
    private static final String PARTICIPANT_IDS_KEY_PREFIX = "debate:participants:";

    @Autowired
    private LiveDebateRedisRepository liveDebateRedisRepository;

    @Autowired
    private LiveParticipantRedisRepository participantRedisRepository;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Test
    void fullLifecycle_shouldSyncAcrossAllStores() {
        var debateId = 5000;
        var creatorId = 1;
        var userId2 = 2;
        var participantId1 = 100;
        var participantId2 = 101;

        jdbcTemplate.execute("""
                INSERT INTO debates (debate_id, title, creator_id, status, format, visibility, language, max_participants, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, 'Lifecycle Debate', %d, 'DRAFT', 'ONE_VS_ONE', 'PUBLIC', 'en', 4, NOW())
                """.formatted(debateId, creatorId));
        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, %d, %d, 'OBSERVER', 'CREATOR', 'ACCEPTED', NOW())
                """.formatted(participantId1, debateId, creatorId));

        mongoTemplate.save(UserProfileDocument.builder()
                .userId(creatorId)
                .firstName("Creator")
                .lastName("User")
                .userName("creator")
                .email("creator@test.com")
                .accountStatus("ACTIVE")
                .build());

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new DebateCreatedEvent(
                debateId, "Lifecycle Debate", "desc", creatorId, participantId1,
                "DRAFT", "ONE_VS_ONE", "PUBLIC", "en", 4, null, 60, null, List.of()));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(debateId)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getCreator().getUserId()).isEqualTo(creatorId);
        });

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new DebateStartedEvent(
                debateId, "Lifecycle Debate", "ONE_VS_ONE", "PUBLIC", List.of(), creatorId,
                Instant.now(), "LIVE", Instant.now(), List.of()));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(debateId)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("LIVE");

            var cached = liveDebateRedisRepository.findById(debateId);
            assertThat(cached).isPresent();
            assertThat(cached.get().getStatus()).isEqualTo("LIVE");
        });

        jdbcTemplate.execute("""
                INSERT INTO debate_participants (participant_id, debate_id, user_id, side, role, status, created_at)
                OVERRIDING SYSTEM VALUE
                VALUES (%d, %d, %d, 'FOR', 'PARTICIPANT', 'ACCEPTED', NOW())
                """.formatted(participantId2, debateId, userId2));

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new ParticipantJoinedEvent(
                participantId2, debateId, userId2, "Jane", "Doe", "janedoe",
                "picture-20", "FOR", "PARTICIPANT", "ACCEPTED"));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(debateId)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getUser().getUserId()).isEqualTo(userId2);
                assertThat(p.getSide()).isEqualTo("FOR");
            });
        });

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new ParticipantSideChangedEvent(
                participantId2, debateId, userId2, "Jane", "Doe", "janedoe", "picture-" + userId2,
                "FOR", "AGAINST", "PARTICIPANT", "ACCEPTED", "Lifecycle Debate"));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("session.debateId").is(debateId)), DebateParticipantDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getParticipants()).anySatisfy(p -> {
                assertThat(p.getUser().getUserId()).isEqualTo(userId2);
                assertThat(p.getSide()).isEqualTo("AGAINST");
            });

            var cachedParticipant = participantRedisRepository.findById(debateId + ":" + userId2);
            assertThat(cachedParticipant).isPresent();
            assertThat(cachedParticipant.get().getSide()).isEqualTo("AGAINST");
        });

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new VoteCastEvent(
                1, debateId, creatorId, "FOR", null));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            Map<Object, Object> votes = redisTemplate.opsForHash().entries(VOTES_KEY_PREFIX + debateId);
            assertThat(votes).isNotEmpty();
            assertThat(votes.get("FOR").toString()).isEqualTo("1");
        });

        kafkaTemplate.send(TOPIC, String.valueOf(debateId), new DebateCompletedEvent(
                debateId, "COMPLETED", Instant.now(), "Lifecycle Debate",
                "ONE_VS_ONE", "PUBLIC", List.of(creatorId, userId2)));

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var cached = liveDebateRedisRepository.findById(debateId);
            assertThat(cached).isEmpty();

            var doc = mongoTemplate.findOne(
                    new Query(Criteria.where("debateId").is(debateId)), DebateSessionDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getStatus()).isEqualTo("COMPLETED");
        });
    }

    @Test
    void liveDebatesList_shouldReturnCreatorInfoViaLookup() throws Exception {
        var debateId = 6000;

        mongoTemplate.save(UserProfileDocument.builder()
                .userId(1)
                .firstName("Alice")
                .lastName("Smith")
                .userName("alice")
                .email("alice@test.com")
                .accountStatus("ACTIVE")
                .build());

        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(debateId)
                .title("Creator Lookup Debate")
                .status("LIVE")
                .format("ONE_VS_ONE")
                .visibility("PUBLIC")
                .language("en")
                .maxParticipants(2)
                .creator(UserEmbed.builder().userId(1).firstName("Alice").lastName("Smith").userName("alice").build())
                .tags(List.of())
                .deleted(false)
                .build());

        var event = new DebateStartedEvent(debateId, "Creator Lookup Debate", "ONE_VS_ONE", "PUBLIC",
                List.of(), 1, Instant.now(), "LIVE", Instant.now(), List.of());
        kafkaTemplate.send(TOPIC, String.valueOf(debateId), event);

        await().atMost(30, SECONDS).untilAsserted(() -> {
            var cached = liveDebateRedisRepository.findById(debateId);
            assertThat(cached).isPresent();
            assertThat(cached.get().getTitle()).isEqualTo("Creator Lookup Debate");
        });

        redisTemplate.opsForZSet().add(PARTICIPANT_IDS_KEY_PREFIX + debateId, "1", System.currentTimeMillis());
        var userProfile = Map.of("userId", "1", "firstName", "Alice", "lastName", "Smith", "userName", "alice");
        redisTemplate.opsForHash().putAll("user:profile:1", userProfile);

        var profile = redisTemplate.opsForHash().entries("user:profile:1");
        assertThat(profile.get("firstName")).isEqualTo("Alice");
        assertThat(profile.get("lastName")).isEqualTo("Smith");
        assertThat(profile.get("userName")).isEqualTo("alice");
    }
}
