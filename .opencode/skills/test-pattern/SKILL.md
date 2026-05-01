---
name: test-pattern
description: Write unit and integration tests following project test conventions with Mockito, Testcontainers, and fixture builders
---

## When to use
When you need to write unit tests (`*Test.java`) or integration tests (`*IT.java`) for services, mappers, controllers, or sync listeners.

## Test Structure

```
src/test/java/com/founder/debateapp/
├── config/
│   ├── BaseIT.java              # Integration test base (Testcontainers + auth + cleanup)
│   └── TestMailConfig.java      # @Primary stubs for mail + MongoDB in tests
├── fixture/
│   ├── UserFixture.java         # User entity builder
│   ├── DebateFixture.java       # Debate entity builder
│   └── DocumentFixture.java     # MongoDB document/embed builder
├── unit/
│   ├── service/
│   │   ├── DebateServiceTest.java        # 12 tests
│   │   ├── ParticipantServiceTest.java   # 12 tests
│   │   ├── VoteServiceTest.java          # 5 tests
│   │   ├── ArgumentServiceTest.java      # 9 tests
│   │   ├── ReactionServiceTest.java      # 4 tests
│   │   ├── ChatServiceTest.java          # 11 tests
│   │   ├── OutboxHelperTest.java         # 4 tests
│   │   ├── OutboxProcessorTest.java      # 3 tests
│   │   ├── ParticipantDocumentServiceTest.java  # 13 tests
│   │   ├── SessionServiceTest.java       # 6 tests
│   │   └── UserServiceTest.java          # 13 tests
│   └── mapper/
│       └── DocumentMapperTest.java       # 8 tests
└── integration/
    └── controller/
        ├── AuthenticationControllerIT.java   # 9 tests
        ├── UserControllerIT.java             # 11 tests
        ├── DebateControllerIT.java           # 11 tests
        ├── DebateQueryControllerIT.java      # 13 tests
        ├── DebateSessionControllerIT.java    # 13 tests
        ├── DebateParticipantControllerIT.java # 17 tests
        ├── DebateVoteControllerIT.java       # 7 tests
        ├── DebateActionControllerIT.java     # 7 tests
        └── DebateChatControllerIT.java       # 8 tests
```

## Unit Tests (`*Test.java`)

### Rules
- **Framework:** JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`)
- **No DB:** All repositories are `@Mock`, no Spring context
- **Naming:** `methodName_scenario_expectedBehavior`
- **No comments** except Given/When/Then labels
- **One assertion per concept** — but multiple assertions per test is OK

### Template

```java
@ExtendWith(MockitoExtension.class)
class SomeServiceTest {

    @Mock private SomeRepository repository;
    @Mock private SomeMapper mapper;
    @InjectMocks private SomeService service;

    @Test
    void methodName_scenario_expectedBehavior() {
        // Given
        var entity = Fixture.builder().build();
        when(repository.findById(1)).thenReturn(Optional.of(entity));

        // When
        var result = service.getById(1);

        // Then
        assertThat(result).isNotNull();
        verify(repository).findById(1);
    }

    @Test
    void methodName_badScenario_shouldThrow() {
        // Given
        when(repository.findById(1)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> service.getById(1))
                .isInstanceOf(SomeException.class);
    }
}
```

### Test Coverage Per Service

| Service | Test Scenarios |
|---------|---------------|
| **DebateService** | CRUD, ownership check, start/end/cancel lifecycle transitions, invalid transitions |
| **ParticipantService** | join (PUBLIC only, status check DRAFT/SCHEDULED/LIVE), invite (creator only), accept/decline/leave/kick, duplicate check |
| **VoteService** | LIVE check, create vs update, getVoteCounts, non-existent debate |
| **ArgumentService** | LIVE check, participant check, OBSERVER block, ownership, cursor pagination |
| **ReactionService** | LIVE check, participant check, OBSERVER block |
| **ChatService** | visibility access (PUBLIC/INVITE_ONLY), ownership, send/edit/delete, cursor pagination |
| **DocumentMapper** | All mapping methods, nested user field flattening |

### What to Mock

| Layer | Mock Strategy |
|-------|--------------|
| JPA Repository | `@Mock` — return entities/Optional |
| MongoTemplate Repository | `@Mock` — return document lists |
| Mapper (MapStruct/Manual) | `@Mock` — return mock DTOs |
| OutboxHelper | `@Mock` — verify `publishAndSave()` called with correct args |
| EventMapper | `@Mock` — verify event DTO creation |
| SessionService | `@Mock` — return DebateSessionDocument |
| ParticipantDocumentService | `@Mock` — return ParticipantItem, boolean checks |

### Stubbing Rules

1. **Only stub what the test actually uses** — Mockito strict mode rejects unnecessary stubbings
2. **Don't stub the same method twice** — use `thenReturn()` once per method
3. **Use `any()` for save operations** — IDs are generated, not predictable
4. **Use `eq()` + `any()` combo** when mixing exact and wildcard matchers

## Integration Tests (`*IT.java`)

### Architecture

```
MockMvc HTTP request
    → JwtFilter (validates JWT, loads User from PG)
    → Controller → Service → PG Repository / MongoDB Repository
    → @TransactionalEventListener(AFTER_COMMIT) + @Async
    → SyncListener → MongoDB projection

Testcontainers: real PG 17 + MongoDB 8 containers
Flyway: V1-V6 migrations auto-run (schema + seed data)
Clean state: @BeforeEach truncates all tables + drops MongoDB collections
```

### Rules
- **Framework:** `@SpringBootTest` + Testcontainers (real PG + MongoDB)
- **Extends `BaseIT`** — provides containers, auth helpers, cleanup
- **Profile:** `@ActiveProfiles("test")` — disables MongoSeeder (`@Profile("dev")`)
- **HTTP:** `MockMvc` with real JWT authentication (no `@WithMockUser`)
- **No `@MockBean`** — use real DB operations and API calls
- **Async:** `SyncTaskExecutor` override — `@Async` methods run synchronously in tests
- **Clean state:** `@BeforeEach` truncates PG + drops MongoDB
- **Naming:** `methodName_scenario_expectedBehavior`
- **Comments:** `// Given`, `// When`, `// Then`

### Key Infrastructure Details

- **Singleton containers:** No `@Container`/`@Testcontainers` annotations. Manual `static { start() }` block prevents container restart between test classes.
- **Hibernate 7 + PG enum:** `@PostConstruct` converts enum columns to varchar for test compatibility.
- **TestMailConfig:** `@Primary` beans override `MongoConfig`'s hardcoded host:port with Testcontainers URI.
- **Bean override:** `spring.main.allow-bean-definition-overriding: true` required in test profile.
- **Spring Boot 4 import:** `@AutoConfigureMockMvc` is at `org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc`.
- **@Order on handlers:** `DebateExceptionHandler` + `UserExceptionHandler` use `@Order(1)`, `GlobalExceptionHandler` uses `@Order()` (lowest priority).

### BaseIT Template

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestMailConfig.class, BaseIT.SyncExecutorConfig.class})
public abstract class BaseIT {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("debate_app_test");
    static MongoDBContainer mongo = new MongoDBContainer("mongo:8");
    static { postgres.start(); mongo.start(); }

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
    }

    private static boolean enumsConverted = false;

    @PostConstruct
    void convertEnumColumns() {
        if (enumsConverted) return;
        enumsConverted = true;
        jdbcTemplate.execute("ALTER TABLE debates ALTER COLUMN status TYPE varchar(30)");
        // ... all enum columns converted to varchar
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
                .firstName(firstName).lastName(lastName).userName(userName)
                .email(email).password(passwordEncoder.encode("Password123"))
                .birthDate(LocalDate.of(2000, 1, 1))
                .accountLocked(false).enabled(true)
                .roles(List.of(role)).build());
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
```

### test profile config

File: `src/test/resources/application-test.yml`

```yaml
spring:
  main:
    allow-bean-definition-overriding: true
  jpa:
    hibernate:
      ddl-auto: validate
    properties:
      hibernate:
        type:
          preferred_enum_jdbc_type: 12
  flyway:
    enabled: true
    clean-disabled: false

application:
  security:
    jwt:
      secret-key: u+qgOC7/7sHM+Ogi/g7Jl42YHAqB7ZXKhr56E5SE654=
      expiration: 8640000
```

### Controller IT Template

```java
class SomeControllerIT extends BaseIT {

    @Test
    void create_withValidRequest_returns200() throws Exception {
        // Given
        var user = saveUser();
        var token = authToken(user);
        var request = new SomeCreateRequest("value");

        // When / Then
        mockMvc.perform(post("/debate")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("value"));
    }

    @Test
    void create_withoutAuth_returns401() throws Exception {
        mockMvc.perform(post("/debate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
```

### Data Setup Patterns

**PG-First test data** (DebateControllerIT, SessionControllerIT, etc.):
- Create data via API calls → verify PG + response
- Or create directly via repositories → test API reads
- Set debate status directly via repository for status-dependent tests

**MongoDB Read test data** (DebateQueryControllerIT):
- Insert MongoDB documents via `sessionMongoRepository` → test GET endpoints
- Insert participant documents via `participantMongoRepository` for visibility checks
- For INVITE_ONLY tests: insert session with visibility=INVITE_ONLY + participant with ACCEPTED status

**Mongo-First test data** (ActionControllerIT, ChatControllerIT):
- Insert `DebateSessionDocument` in MongoDB with status="LIVE"
- Insert `DebateParticipantDocument` in MongoDB with participant entries
- For INVITE_ONLY chat: insert session with visibility=INVITE_ONLY + participant with ACCEPTED status

### IT Coverage Per Controller

| IT Class | Tests | Key Scenarios |
|----------|-------|---------------|
| **AuthenticationControllerIT** | 9 | register (valid, duplicate email/username, invalid email), login (valid, wrong password, nonexistent), activate (valid, invalid token) |
| **UserControllerIT** | 11 | get/update/patch/delete profile, email change (correct/wrong password), password confirm, profile CRUD |
| **DebateControllerIT** | 11 | CRUD, ownership (non-creator update/delete/patch → 403), INVITE_ONLY create, auth check |
| **DebateSessionControllerIT** | 13 | start (DRAFT/SCHEDULED→LIVE), end (LIVE→COMPLETED), cancel (DRAFT/LIVE/SCHEDULED→CANCELLED), invalid transitions, non-creator end/cancel → 403, double start → 403 |
| **DebateParticipantControllerIT** | 17 | join PUBLIC/LIVE, join COMPLETED/CANCELLED/INVITE_ONLY → 403, invite (creator/non-creator), invite already participant, accept/decline, wrong-user accept, leave (participant/creator), kick (creator/non-creator), invite to INVITE_ONLY |
| **DebateVoteControllerIT** | 7 | vote LIVE/DRAFT/COMPLETED/CANCELLED, update existing, non-existent debate, non-participant can vote |
| **DebateActionControllerIT** | 7 | argument (participant/non-participant/OBSERVER/DRAFT), update (owner), reaction (participant/non-participant) |
| **DebateChatControllerIT** | 8 | send/edit/delete (owner/non-owner), reply, INVITE_ONLY (invited/stranger), non-existent debate |
| **DebateQueryControllerIT** | 13 | list (paginated, filter), detail (PUBLIC/404), INVITE_ONLY visibility: detail/arguments/chat/participants/votes (stranger→403, participant→200) |

## Fixture Builders

### Pattern

```java
public class SomeFixture {

    public static Entity.Builder builder() {
        return Entity.builder()
                .field1("default")
                .field2(42);
    }

    public static Entity defaultEntity() { return builder().build(); }
    public static Entity withId(Integer id) { return builder().id(id).build(); }
    public static Entity liveEntity(Integer id, User creator) {
        return builder().id(id).creator(creator).status("LIVE").build();
    }
}
```

### Available Fixtures

| Fixture | Methods |
|---------|---------|
| **UserFixture** | `defaultUser()`, `withId(id)`, `withIdAndEmail(id, email)`, `creator()`, `participant()`, `observer()`, `stranger()` |
| **DebateFixture** | `defaultDebate(creator)`, `withId(id, creator)`, `liveDebate(id, creator)`, `completedDebate(id, creator)`, `inviteOnlyDebate(id, creator)` |
| **DocumentFixture** | `publicSession(debateId)`, `userEmbed()`, `participantItem()`, `participantDocument()`, `argumentItem()`, `messageItem()` |

## Run Commands

```bash
./mvnw.cmd test -pl . -Dtest="!*IT"           # Unit tests only (fast)
./mvnw.cmd test -pl . -Dtest="*IT"             # Integration tests only (slow, containers)
./mvnw.cmd test                                  # All tests
```

## Do / Don't

| Do | Don't |
|----|-------|
| Use `assertThat` (AssertJ) | Use `assertEquals` (JUnit) |
| Use `assertThatThrownBy` for exceptions | Use `@Test(expected=...)` |
| Use fixture builders for test data | Use `new Entity()` with setters |
| Verify mock interactions | Only verify return values |
| Clean state in `@BeforeEach` for IT | Rely on test order |
| Test both happy path AND exceptions | Only test happy path |
| Use `@ExtendWith(MockitoExtension.class)` | Use `MockitoAnnotations.openMocks()` |
| Stub only what's needed | Over-stub (causes UnnecessaryStubbingException) |
| Use `@ActiveProfiles("test")` on IT classes | Rely on dev profile in tests |
| Use `TRUNCATE ... CASCADE` for PG cleanup | Use `repository.deleteAll()` (FK issues) |
| Use `SyncTaskExecutor` for deterministic async | Use `Thread.sleep()` or Awaitility |
| Create data via API or repository in IT | Use `@MockBean` to replace real beans |
| Test visibility (INVITE_ONLY) access | Only test PUBLIC happy path |
| Test all debate status transitions | Only test one status |
| Test non-creator permission checks | Only test creator operations |
| Use `@Order(1)` on domain exception handlers | Let catch-all return 500 for domain exceptions |
