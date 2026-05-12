package com.founder.debateapp.integration.kafka;

import com.founder.debateapp.config.KafkaTestContainer;
import com.founder.debateapp.config.MongoTestContainer;
import com.founder.debateapp.config.PostgresTestContainer;
import com.founder.debateapp.config.RedisTestContainer;
import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.document.debate.embed.UserEmbed;
import com.founder.debateapp.document.user.UserProfileDocument;
import com.founder.debateapp.event.kafka.ProfileUpdatedEvent;
import com.founder.debateapp.event.kafka.UserCreatedEvent;
import com.founder.debateapp.event.kafka.UserDeletedEvent;
import com.founder.debateapp.event.kafka.UserSoftDeletedEvent;
import com.founder.debateapp.event.kafka.UserUpdatedEvent;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.Executor;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.data.mongodb.core.query.Criteria.where;
import static org.springframework.data.mongodb.core.query.Query.query;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({UserEventConsumerIT.SyncExecutorConfig.class, UserEventConsumerIT.KafkaProducerConfig.class})
@TestPropertySource(properties = {
        "spring.config.import=optional:configserver:",
        "spring.kafka.listener.ack-mode=MANUAL_IMMEDIATE",
        "spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
        "spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer"
})
@Disabled("Kafka IT requires complex container setup")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UserEventConsumerIT {

    static {
        PostgresTestContainer.getInstance();
        MongoTestContainer.getInstance();
        RedisTestContainer.getInstance();
        KafkaTestContainer.getInstance();
    }

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresTestContainer::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresTestContainer::getUsername);
        registry.add("spring.datasource.password", PostgresTestContainer::getPassword);
        registry.add("spring.data.mongodb.uri", () ->
                MongoTestContainer.getConnectionString() + "/debate_test");
        registry.add("spring.data.mongodb.host", MongoTestContainer::getHost);
        registry.add("spring.data.mongodb.port", MongoTestContainer::getPort);
        registry.add("spring.data.mongodb.database", () -> "debate_test");
        registry.add("spring.data.redis.host", RedisTestContainer::getHost);
        registry.add("spring.data.redis.port", RedisTestContainer::getPort);
        registry.add("spring.kafka.bootstrap-servers", KafkaTestContainer::getBootstrapServers);
    }

    @TestConfiguration
    static class SyncExecutorConfig {

        @Bean
        @Primary
        public Executor applicationTaskExecutor() {
            return Runnable::run;
        }
    }

    @TestConfiguration
    static class KafkaProducerConfig {

        @Bean
        @Primary
        public ProducerFactory<String, Object> producerFactory() {
            Map<String, Object> props = new java.util.HashMap<>();
            props.put(org.apache.kafka.clients.producer.ProducerConfig.BOOTSTRAP_SERVERS_CONFIG,
                    KafkaTestContainer.getBootstrapServers());
            props.put(org.apache.kafka.clients.producer.ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG,
                    org.apache.kafka.common.serialization.StringSerializer.class);
            props.put(org.apache.kafka.clients.producer.ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG,
                    org.springframework.kafka.support.serializer.JsonSerializer.class);
            return new DefaultKafkaProducerFactory<>(props);
        }

        @Bean
        @Primary
        public KafkaTemplate<String, Object> kafkaTemplate(ProducerFactory<String, Object> pf) {
            return new KafkaTemplate<>(pf);
        }
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE outbox_events, votes, debate_outcomes, debate_tags, debate_participants, debates, tags RESTART IDENTITY CASCADE");
        Set<String> collections = mongoTemplate.getCollectionNames();
        for (String collection : collections) {
            if (!collection.startsWith("system.")) {
                mongoTemplate.dropCollection(collection);
            }
        }
        Objects.requireNonNull(redisTemplate.getConnectionFactory()).getConnection()
                .serverCommands().flushAll();
    }

    // ── UserCreated ──────────────────────────────────────────────────────

    @Test
    void userCreated_validEvent_shouldUpsertProfileInMongo() {
        var event = new UserCreatedEvent(1, "john@test.com", "John", "Doe", "johndoe", true);

        kafkaTemplate.send("user.events", "1", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(1)),
                    UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getFirstName()).isEqualTo("John");
            assertThat(doc.getLastName()).isEqualTo("Doe");
            assertThat(doc.getUserName()).isEqualTo("johndoe");
            assertThat(doc.getEmail()).isEqualTo("john@test.com");
            assertThat(doc.getEnabled()).isTrue();
            assertThat(doc.getDeleted()).isFalse();
        });
    }

    @Test
    void userCreated_validEvent_shouldNotWriteToRedis() {
        var event = new UserCreatedEvent(2, "jane@test.com", "Jane", "Smith", "janesmith", true);

        kafkaTemplate.send("user.events", "2", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(2)),
                    UserProfileDocument.class);
            assertThat(doc).isNotNull();
        });

        assertThat(redisTemplate.hasKey("user:profile:2")).isFalse();
    }

    // ── UserUpdated ──────────────────────────────────────────────────────

    @Test
    void userUpdated_existingProfile_shouldUpsertAndRefreshCache() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(3).firstName("Old").lastName("Name").userName("oldname")
                .email("old@test.com").enabled(true).deleted(false).build());
        seedRedisProfile(3, "Old", "Name", "oldname", null);

        var event = new UserUpdatedEvent(3, "updated@test.com", "Updated", "User", "updname", false);
        kafkaTemplate.send("user.events", "3", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(3)),
                    UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getFirstName()).isEqualTo("Updated");
            assertThat(doc.getLastName()).isEqualTo("User");
            assertThat(doc.getUserName()).isEqualTo("updname");
            assertThat(doc.getEmail()).isEqualTo("updated@test.com");
            assertThat(doc.getEnabled()).isFalse();
        });

        assertThat(redisTemplate.opsForHash().get("user:profile:3", "firstName"))
                .isEqualTo("Updated");
        assertThat(redisTemplate.opsForHash().get("user:profile:3", "lastName"))
                .isEqualTo("User");
        assertThat(redisTemplate.opsForHash().get("user:profile:3", "username"))
                .isEqualTo("updname");
    }

    @Test
    void userUpdated_notCached_shouldSkipRedisRefresh() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(4).firstName("Skip").lastName("Cache").userName("skipcache")
                .email("skip@test.com").enabled(true).build());

        var event = new UserUpdatedEvent(4, "newskip@test.com", "NewSkip", "NewCache", "newskip", true);
        kafkaTemplate.send("user.events", "4", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(4)),
                    UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getFirstName()).isEqualTo("NewSkip");
        });

        assertThat(redisTemplate.hasKey("user:profile:4")).isFalse();
    }

    // ── ProfileUpdated ───────────────────────────────────────────────────

    @Test
    void profileUpdated_existingProfile_shouldPartialUpdateAndRefreshCache() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(5).firstName("Pro").lastName("File").userName("profile")
                .email("pro@test.com").enabled(true).bio("Old bio")
                .education("Old school").profilePictureId("old.jpg").location("Old town").build());
        seedRedisProfile(5, "Pro", "File", "profile", "old.jpg");

        var event = new ProfileUpdatedEvent(5, "New bio", "MIT", "new.jpg", "Istanbul");
        kafkaTemplate.send("user.events", "5", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(5)),
                    UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getBio()).isEqualTo("New bio");
            assertThat(doc.getEducation()).isEqualTo("MIT");
            assertThat(doc.getProfilePictureId()).isEqualTo("new.jpg");
            assertThat(doc.getLocation()).isEqualTo("Istanbul");
        });

        assertThat(redisTemplate.opsForHash().get("user:profile:5", "avatarUrl"))
                .isEqualTo("new.jpg");
    }

    // ── UserSoftDeleted ──────────────────────────────────────────────────

    @Test
    void userSoftDeleted_existingProfile_shouldMarkAndAnonymizeAndInvalidateCache() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(6).firstName("Soft").lastName("Delete").userName("softdel")
                .email("soft@test.com").enabled(true).deleted(false).build());
        UserEmbed userEmbed = UserEmbed.builder()
                .userId(6).firstName("Soft").lastName("Delete").userName("softdel").build();
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(100).title("Test Debate").creator(userEmbed).build(),
                "debate_sessions");
        seedRedisProfile(6, "Soft", "Delete", "softdel", null);

        var event = new UserSoftDeletedEvent(6);
        kafkaTemplate.send("user.events", "6", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(6)),
                    UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getDeleted()).isTrue();
            assertThat(doc.getFirstName()).isEqualTo("[Deleted User]");
            assertThat(doc.getEnabled()).isFalse();

            var debateDoc = mongoTemplate.findOne(query(where("debateId").is(100)),
                    DebateSessionDocument.class, "debate_sessions");
            assertThat(debateDoc).isNotNull();
            assertThat(debateDoc.getCreator().getFirstName()).isEqualTo("[Deleted User]");
            assertThat(debateDoc.getCreator().getLastName()).isEmpty();
            assertThat(debateDoc.getCreator().getUserName()).isEqualTo("[Deleted User]");
        });

        assertThat(redisTemplate.hasKey("user:profile:6")).isFalse();
    }

    // ── UserDeleted ──────────────────────────────────────────────────────

    @Test
    void userDeleted_existingProfile_shouldDeleteAndAnonymizeAndInvalidateCache() {
        mongoTemplate.save(UserProfileDocument.builder()
                .userId(7).firstName("Hard").lastName("Delete").userName("harddel")
                .email("hard@test.com").enabled(true).deleted(false).build());
        UserEmbed userEmbed = UserEmbed.builder()
                .userId(7).firstName("Hard").lastName("Delete").userName("harddel").build();
        mongoTemplate.save(DebateSessionDocument.builder()
                .debateId(200).title("Another Debate").creator(userEmbed).build(),
                "debate_sessions");
        seedRedisProfile(7, "Hard", "Delete", "harddel", null);

        var event = new UserDeletedEvent(7);
        kafkaTemplate.send("user.events", "7", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(query(where("userId").is(7)),
                    UserProfileDocument.class);
            assertThat(doc).isNull();

            var debateDoc = mongoTemplate.findOne(query(where("debateId").is(200)),
                    DebateSessionDocument.class, "debate_sessions");
            assertThat(debateDoc).isNotNull();
            assertThat(debateDoc.getCreator().getFirstName()).isEqualTo("[Deleted User]");
        });

        assertThat(redisTemplate.hasKey("user:profile:7")).isFalse();
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private void seedRedisProfile(Integer userId, String firstName, String lastName,
                                  String username, String avatarUrl) {
        var profile = CachedUserProfile.builder()
                .userId(userId)
                .firstName(firstName)
                .lastName(lastName)
                .username(username)
                .profilePictureId(avatarUrl)
                .build();
        redisTemplate.opsForHash().putAll("user:profile:" + userId, profile.toMap());
    }
}
