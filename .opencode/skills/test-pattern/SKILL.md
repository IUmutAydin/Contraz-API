---
name: test-pattern
description: Write unit and integration tests following project test conventions with Mockito, Testcontainers, Awaitility, and fixture builders
---

## When to use

When you need to write unit tests (`*Test.java`), integration tests (`*IT.java`), or Kafka integration tests for any service.

**Service-specific test plans live in each service's own `AGENTS.md`.** This skill defines the shared patterns, templates, and conventions.

---

## 1. Directory Convention

```
src/test/java/.../<service>/
├── unit/
│   ├── service/          ← *ServiceTest.java (Mockito, no Spring)
│   ├── mapper/           ← *MapperTest.java (MapStruct generated impl)
│   └── security/         ← JwtServiceTest etc.
├── integration/
│   ├── controller/       ← *ControllerIT.java (MockMvc + Testcontainers)
│   └── kafka/            ← *ProducerIT.java / *ConsumerIT.java
└── config/               ← BaseIT, test configs, fixture helpers
```

---

## 2. Unit Tests (`*Test.java`)

### Rules

| Rule | Detail |
|------|--------|
| Framework | JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`) |
| No Spring | No context load, no DB. All collaborators are `@Mock` |
| Naming | `methodName_scenario_expectedBehavior` |
| Assertions | AssertJ (`assertThat`, `assertThatThrownBy`) |
| Fixtures | Use Lombok `@Builder` on entities — `Entity.builder().id(1).build()` |
| No comments | Unless requested |

### Template

```java
@ExtendWith(MockitoExtension.class)
class SomeServiceTest {

    @Mock private SomeRepository repository;
    @Mock private SomeMapper mapper;
    @InjectMocks private SomeService service;

    @Test
    void getById_found_shouldReturn() {
        var entity = SomeEntity.builder().id(1).name("test").build();
        var response = SomeResponse.builder().id(1).name("test").build();
        when(repository.findById(1)).thenReturn(Optional.of(entity));
        when(mapper.toResponse(entity)).thenReturn(response);

        var result = service.getById(1);

        assertThat(result).isEqualTo(response);
        verify(repository).findById(1);
    }

    @Test
    void getById_notFound_shouldThrow() {
        when(repository.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(99))
                .isInstanceOf(SomeException.class);
    }
}
```

### Mock Strategy

| Layer | Strategy |
|-------|----------|
| JPA Repository | `@Mock` — return `Optional.of(entity)` or `Optional.empty()` |
| MongoTemplate Repo | `@Mock` — return document lists or `Document` |
| MapStruct Mapper | `@Mock` — return pre-built DTOs |
| OutboxHelper / EventProducer | `@Mock` — `verify()` call happened |
| RedisTemplate | `@Mock` — return cached values, verify ops |
| PasswordEncoder | `@Mock` — `when(encoder.matches(...)).thenReturn(true/false)` |
| EmailService | `@Mock` — `doNothing().when(...)` for void methods |

---

## 3. Integration Tests (`*IT.java`)

### Architecture

```
MockMvc HTTP request
    → HeaderAuthFilter (reads X-User-* headers)
    → Controller → Service → PG / MongoDB / Redis
```

**No JWT in IT.** Tests set headers directly: `X-Gateway-Secret`, `X-User-Id`, `X-User-Email`, `X-User-Roles`.

### Spring Boot 4.x Import Paths

```
@AutoConfigureMockMvc    → org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@MockBean (REMOVED)      → Use @TestConfiguration + @Primary beans instead
```

`@MockBean` was removed in Spring Boot 4.x. Replace with:
- `@TestConfiguration` class with `@Bean @Primary` that returns a no-op implementation
- For KafkaTemplate: override `send()` methods to return `CompletableFuture.completedFuture(null)`
- For JavaMailSender: return no-op sender

### Container Strategy

**Singleton pattern** — container started once in static block, shared across all IT classes:

```java
public class PostgresTestContainer {
    private static final PostgreSQLContainer<?> INSTANCE;
    static {
        INSTANCE = new PostgreSQLContainer<>("postgres:17-alpine")
                .withDatabaseName("service_db_test");
        INSTANCE.start();
    }
    public static PostgreSQLContainer<?> getInstance() { return INSTANCE; }
    public static String getJdbcUrl() { return INSTANCE.getJdbcUrl(); }
    public static String getUsername() { return INSTANCE.getUsername(); }
    public static String getPassword() { return INSTANCE.getPassword(); }
}
```

BaseIT references singleton — never `@Container` static field (causes per-class lifecycle issues):

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestMailConfig.class, TestKafkaConfig.class, BaseIT.SyncExecutorConfig.class})
public abstract class BaseIT {

    static { PostgresTestContainer.getInstance(); }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", PostgresTestContainer::getJdbcUrl);
        registry.add("spring.datasource.username", PostgresTestContainer::getUsername);
        registry.add("spring.datasource.password", PostgresTestContainer::getPassword);
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute("TRUNCATE TABLE ... RESTART IDENTITY CASCADE");
    }
}
```

### Test Configs

Every service's BaseIT imports a standard set:

| Config | Purpose |
|--------|---------|
| `TestMailConfig` | No-op `JavaMailSender` (email never sent) |
| `TestKafkaConfig` | `KafkaTemplate` with `send()` overridden to no-op |
| `SyncExecutorConfig` | `Executor` bean → `Runnable::run` (deterministic async) |

### Auth Header Pattern

```java
mockMvc.perform(get("/resource")
        .header("X-Gateway-Secret", "test-gateway-secret")
        .header("X-User-Id", userId.toString())
        .header("X-User-Email", email)
        .header("X-User-Roles", "USER"))
```

The `gateway.secret` value comes from `application-test.yml`.

### Controller IT Template

```java
class SomeControllerIT extends BaseIT {

    @Test
    void create_validRequest_returns200() throws Exception {
        mockMvc.perform(post("/resource")
                        .header("X-Gateway-Secret", gatewaySecret)
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "test@test.com")
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());
    }

    @Test
    void create_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/resource")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
```

### PG Cleanup

```java
jdbcTemplate.execute("TRUNCATE TABLE child, parent RESTART IDENTITY CASCADE");
```

Never use `repository.deleteAll()` — FK constraint violations.

### Enum Column Handling (PostgreSQL)

If the service uses PG native enums (`CREATE TYPE ... AS ENUM`), convert to varchar in test:

```java
jdbcTemplate.execute("ALTER TABLE tokens ALTER COLUMN type TYPE varchar(30)");
jdbcTemplate.execute("ALTER TABLE tokens ALTER COLUMN status TYPE varchar(30)");
```

### application-test.yml

Must exist under `src/test/resources/`. Required properties:

```yaml
spring:
  config:
    import: "optional:configserver:"     # Don't fail if config-server absent
  cloud:
    config:
      enabled: false
      fail-fast: false
  datasource: ...                         # Overridden by @DynamicPropertySource
  flyway:
    enabled: true
    clean-disabled: false                 # Required for TRUNCATE ... CASCADE

server:
  servlet:
    context-path: /api/v1                 # Must match production

jwt:
  secret: <base64-key>
  expiration: 86400000

gateway:
  secret: test-gateway-secret

eureka:
  client:
    enabled: false
```

---

## 4. Kafka Tests

### Two Patterns

| Pattern | Where | What |
|---------|-------|------|
| **Producer IT** | Producing service | Verify event published to topic with correct payload |
| **Consumer IT** | Consuming service | Simulate upstream event → verify downstream side-effects |

Both are fully **independent** — no cross-service dependency. The producing service tests its own serialization; the consuming service reconstructs the event format locally.

### Kafka Testcontainer

Shared across all Kafka IT classes in a service:

```java
public class KafkaTestContainer {
    private static final KafkaContainer INSTANCE;
    static {
        INSTANCE = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.6.1")
        );
        INSTANCE.start();
    }
    public static KafkaContainer getInstance() { return INSTANCE; }
}
```

### Producer IT Template

No Spring context — plain JUnit + Testcontainers + Awaitility:

```java
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UserEventProducerIT {

    @Container
    static KafkaContainer kafka = new KafkaContainer(
            DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    private UserEventProducer producer;
    private KafkaConsumer<String, String> verifier;

    @BeforeAll
    void setUp() throws Exception {
        // Create topic
        kafka.execInContainer("kafka-topics", "--bootstrap-server", "localhost:9092",
                "--create", "--if-not-exists", "--topic", "user.events", "--partitions", "1");

        // Wire producer manually
        ProducerFactory<String, Object> pf = ...;
        producer = new UserEventProducer(new KafkaTemplate<>(pf));

        // Wire verifier consumer
        verifier = new KafkaConsumer<>(consumerProps);
        verifier.subscribe(List.of("user.events"));
        verifier.poll(Duration.ofSeconds(2));     // consume initial empty poll
    }

    @Test
    void should_PublishUserCreatedEvent_When_ValidUserProvided() throws Exception {
        producer.publishUserCreated(user);

        var record = awaitRecord();
        assertThat(record.topic()).isEqualTo("user.events");
        assertThat(record.key()).isEqualTo("1");

        var event = objectMapper.readValue(record.value(), UserCreatedEvent.class);
        assertThat(event.userId()).isEqualTo(1);
    }

    private ConsumerRecord<String, String> awaitRecord() {
        return await().atMost(10, SECONDS).until(() -> {
            var records = verifier.poll(Duration.ofMillis(500));
            if (records.isEmpty()) return null;
            return records.iterator().next();
        }, Objects::nonNull);
    }

    @AfterEach void commitOffsets() { verifier.commitSync(); }
    @AfterAll void closeConsumer() { verifier.close(); }
}
```

### Consumer IT Template

Spring Boot context + Testcontainers (PG/Mongo/Redis/Kafka). Test producer sends event, Awaitility verifies side-effect:

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserEventConsumerIT extends BaseIT {

    @Autowired private KafkaTemplate<String, Object> kafkaTemplate;
    @Autowired private MongoTemplate mongoTemplate;
    @Autowired private RedisTemplate<String, Object> redisTemplate;

    @Test
    void should_CreateUserProfile_When_UserCreatedEventReceived() {
        var event = new UserCreatedEvent(1, "john@test.com", "John", "Doe", "johndoe");
        kafkaTemplate.send("user.events", "1", event);

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var doc = mongoTemplate.findOne(
                query(where("userId").is(1)), UserProfileDocument.class);
            assertThat(doc).isNotNull();
            assertThat(doc.getEmail()).isEqualTo("john@test.com");
        });
    }

    @Test
    void should_InvalidateCache_When_UserDeletedEventReceived() {
        // Seed MongoDB + Redis first
        mongoTemplate.save(profileDoc);
        redisTemplate.opsForHash().putAll("user:profile:1", profileMap);

        kafkaTemplate.send("user.events", "1", new UserDeletedEvent(1));

        await().atMost(10, SECONDS).untilAsserted(() -> {
            assertThat(redisTemplate.hasKey("user:profile:1")).isFalse();
        });
    }

    @Test
    void should_AnonymizeUser_When_UserSoftDeletedEventReceived() {
        // Seed UserEmbed in multiple collections
        mongoTemplate.save(sessionDoc);
        mongoTemplate.save(participantDoc);

        kafkaTemplate.send("user.events", "1", new UserSoftDeletedEvent(1));

        await().atMost(10, SECONDS).untilAsserted(() -> {
            var session = mongoTemplate.findOne(query(where("debateId").is(1)), DebateSessionDocument.class);
            assertThat(session.getCreator().getFirstName()).isEqualTo("[Deleted User]");
        });
    }
}
```

### Consumer IT Key Rules

| Rule | Detail |
|------|--------|
| Independent | Events constructed locally, no dependency on user-service |
| Awaitility | `await().untilAsserted(() -> assertThat(...))` for async verification |
| Side-effect verification | Check MongoDB documents, Redis keys, NOT the consumer method return |
| Error handling | Send malformed JSON → verify error handling (log, DLQ, or skip) |
| Offset commit | Consumer uses manual ack (`AckMode.MANUAL_IMMEDIATE`) — verify offset committed |

---

## 5. Run Commands

```bash
# All tests
.\mvnw.cmd test -B -Dtest="*Test,*IT" -DfailIfNoTests=false

# Unit only
.\mvnw.cmd test -B -Dtest="com.founder.<service>.unit.**"

# Integration only
.\mvnw.cmd test -B -Dtest="com.founder.<service>.integration.**"

# Specific test
.\mvnw.cmd test -B -Dtest="com.founder.userservice.unit.service.AuthenticationServiceTest"
```

---

## 6. Do / Don't

| Do | Don't |
|----|-------|
| `assertThat` (AssertJ) | `assertEquals` (JUnit) |
| `assertThatThrownBy` for exceptions | `@Test(expected=...)` |
| `Entity.builder().id(1).build()` | `new Entity()` + setters |
| `verify(mock).method()` | Only assert return values |
| `TRUNCATE ... CASCADE` for PG cleanup | `repository.deleteAll()` |
| Sync executor (`Runnable::run`) | `Thread.sleep()` |
| `X-Gateway-Secret` + `X-User-*` headers | JWT in IT |
| `@ActiveProfiles("test")` | Dev profile in tests |
| Singleton Testcontainers | `@Container` static in BaseIT |
| `@TestConfiguration` + `@Primary` | `@MockBean` (removed in Boot 4.x) |
| Awaitility for async Kafka assertions | `Thread.sleep()` or `CountDownLatch` |
| `optional:configserver:` in test YAML | Hard config-server URL |
| Build producer/consumer manually in Kafka IT | `@EmbeddedKafka` (broken in Kafka 4.x) |
