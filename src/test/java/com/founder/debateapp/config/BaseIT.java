package com.founder.debateapp.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.debateapp.repository.debate.DebateParticipantRepository;
import com.founder.debateapp.repository.debate.DebateRepository;
import com.founder.debateapp.repository.debate.TagRepository;
import com.founder.debateapp.repository.debate.VoteRepository;
import com.founder.debateapp.repository.mongo.DebateActionMongoRepository;
import com.founder.debateapp.repository.mongo.DebateChatMongoRepository;
import com.founder.debateapp.repository.mongo.DebateParticipantMongoRepository;
import com.founder.debateapp.repository.mongo.DebateSessionMongoRepository;
import com.founder.debateapp.repository.outbox.OutboxEventRepository;
import com.founder.debateapp.repository.role.RoleRepository;
import com.founder.debateapp.repository.user.UserRepository;
import com.founder.debateapp.entity.role.Role;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.security.JwtService;
import jakarta.annotation.PostConstruct;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import com.redis.testcontainers.RedisContainer;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Executor;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestMailConfig.class, BaseIT.SyncExecutorConfig.class})
public abstract class BaseIT {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("debate_app_test");

    static MongoDBContainer mongo = new MongoDBContainer("mongo:8");

    static RedisContainer redis = new RedisContainer("redis:7-alpine");

    static {
        postgres.start();
        mongo.start();
        redis.start();
    }

    @Autowired protected MockMvc mockMvc;
    @Autowired protected JwtService jwtService;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected JdbcTemplate jdbcTemplate;
    @Autowired protected MongoTemplate mongoTemplate;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected DebateRepository debateRepository;
    @Autowired protected DebateParticipantRepository participantRepository;
    @Autowired protected VoteRepository voteRepository;
    @Autowired protected TagRepository tagRepository;
    @Autowired protected OutboxEventRepository outboxRepository;
    @Autowired protected DebateSessionMongoRepository sessionMongoRepository;
    @Autowired protected DebateParticipantMongoRepository participantMongoRepository;
    @Autowired protected DebateActionMongoRepository actionMongoRepository;
    @Autowired protected DebateChatMongoRepository chatMongoRepository;

    @Autowired protected PasswordEncoder passwordEncoder;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
        registry.add("spring.data.mongodb.host", () -> mongo.getHost());
        registry.add("spring.data.mongodb.port", () -> mongo.getFirstMappedPort());
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getFirstMappedPort());
    }

    private static boolean enumsConverted = false;

    @PostConstruct
    void convertEnumColumns() {
        if (enumsConverted) return;
        enumsConverted = true;
        jdbcTemplate.execute("ALTER TABLE debates ALTER COLUMN status TYPE varchar(30)");
        jdbcTemplate.execute("ALTER TABLE debates ALTER COLUMN format TYPE varchar(30)");
        jdbcTemplate.execute("ALTER TABLE debates ALTER COLUMN visibility TYPE varchar(30)");
        jdbcTemplate.execute("ALTER TABLE debate_participants ALTER COLUMN side TYPE varchar(20)");
        jdbcTemplate.execute("ALTER TABLE debate_participants ALTER COLUMN role TYPE varchar(20)");
        jdbcTemplate.execute("ALTER TABLE debate_participants ALTER COLUMN status TYPE varchar(20)");
        jdbcTemplate.execute("ALTER TABLE votes ALTER COLUMN side TYPE varchar(20)");
        jdbcTemplate.execute("ALTER TABLE debate_outcomes ALTER COLUMN winning_side TYPE varchar(20)");
        jdbcTemplate.execute("ALTER TABLE debate_outcomes ALTER COLUMN result_type TYPE varchar(20)");
        jdbcTemplate.execute("ALTER TABLE outbox_events ALTER COLUMN aggregate_type TYPE varchar(30)");
        jdbcTemplate.execute("ALTER TABLE outbox_events ALTER COLUMN event_type TYPE varchar(30)");
        jdbcTemplate.execute("ALTER TABLE tokens ALTER COLUMN type TYPE varchar(30)");
        jdbcTemplate.execute("ALTER TABLE tokens ALTER COLUMN status TYPE varchar(30)");
    }

    @BeforeEach
    void cleanDatabases() {
        mongoTemplate.getDb().drop();
        jdbcTemplate.execute(
                "TRUNCATE TABLE debate_outcomes, votes, debate_participants, " +
                        "debate_tags, debates, outbox_events, tokens, user_profiles, " +
                        "user_role, users RESTART IDENTITY CASCADE"
        );
        jdbcTemplate.execute(
                "INSERT INTO role (name, created_at, deleted) VALUES ('USER', NOW(), false) ON CONFLICT (name) DO NOTHING"
        );
    }

    protected User saveUser() {
        return saveUser("test@example.com", "Test", "User", "testuser");
    }

    protected User saveUser(String email, String firstName, String lastName, String userName) {
        var role = roleRepository.findByName("USER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("USER").build()));
        return userRepository.save(User.builder()
                .firstName(firstName)
                .lastName(lastName)
                .userName(userName)
                .email(email)
                .password(passwordEncoder.encode("Password123"))
                .birthDate(LocalDate.of(2000, 1, 1))
                .accountLocked(false)
                .enabled(true)
                .roles(List.of(role))
                .build());
    }

    protected String authToken(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    protected String toJson(Object obj) throws JsonProcessingException {
        return objectMapper.writeValueAsString(obj);
    }

    @org.springframework.context.annotation.Configuration
    static class SyncExecutorConfig {
        @Bean
        @Primary
        public Executor applicationTaskExecutor() {
            return Runnable::run;
        }
    }
}
