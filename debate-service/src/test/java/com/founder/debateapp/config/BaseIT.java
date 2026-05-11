package com.founder.debateapp.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;
import java.util.concurrent.Executor;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestKafkaConfig.class, BaseIT.SyncExecutorConfig.class})
@TestPropertySource(properties = "spring.config.import=optional:configserver:")
public abstract class BaseIT {

    static {
        PostgresTestContainer.getInstance();
        MongoTestContainer.getInstance();
        RedisTestContainer.getInstance();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected MongoTemplate mongoTemplate;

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
    }

    protected String toJson(Object obj) throws JsonProcessingException {
        return objectMapper.writeValueAsString(obj);
    }

    @Configuration
    static class SyncExecutorConfig {

        @Bean
        @Primary
        public Executor applicationTaskExecutor() {
            return Runnable::run;
        }
    }
}
