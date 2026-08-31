package com.founder.debateapp.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "spring.config.import=optional:configserver:")
@Import({RealKafkaConfig.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
public abstract class KafkaBaseIT {

    static {
        PostgresTestContainer.getInstance();
        MongoTestContainer.getInstance();
        RedisTestContainer.getInstance();
        KafkaTestContainer.getInstance();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected MongoTemplate mongoTemplate;

    @Autowired
    protected KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    protected RedisTemplate<String, Object> redisTemplate;

    protected static final String GATEWAY_SECRET = "test-gateway-secret";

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

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE outbox_events, club_memberships, clubs, votes, mvp_votes, debate_outcomes, debate_tags, debate_participants, debates, tags RESTART IDENTITY CASCADE");
        Set<String> collections = mongoTemplate.getCollectionNames();
        for (String collection : collections) {
            if (!collection.startsWith("system.")) {
                mongoTemplate.dropCollection(collection);
            }
        }
    }

    protected String toJson(Object obj) throws JsonProcessingException {
        return objectMapper.writeValueAsString(obj);
    }
}
