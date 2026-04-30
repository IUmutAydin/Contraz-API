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
│   └── BaseIT.java              # Integration test base (Testcontainers)
├── fixture/
│   ├── UserFixture.java         # User entity builder
│   ├── DebateFixture.java       # Debate entity builder
│   └── DocumentFixture.java     # MongoDB document/embed builder
├── unit/
│   ├── service/
│   │   ├── DebateServiceTest.java
│   │   ├── ParticipantServiceTest.java
│   │   ├── VoteServiceTest.java
│   │   ├── ArgumentServiceTest.java
│   │   ├── ReactionServiceTest.java
│   │   └── ChatServiceTest.java
│   └── mapper/
│       └── DocumentMapperTest.java
└── integration/
    ├── controller/
    │   ├── DebateControllerIT.java
    │   ├── DebateQueryControllerIT.java
    │   ├── DebateSessionControllerIT.java
    │   ├── DebateParticipantControllerIT.java
    │   ├── DebateVoteControllerIT.java
    │   ├── DebateActionControllerIT.java
    │   └── DebateChatControllerIT.java
    └── sync/
        └── DebateSyncListenerIT.java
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
| **DebateService** | CRUD, ownership check, start/end/cancel lifecycle transitions |
| **ParticipantService** | join (PUBLIC only), invite (creator only), accept/decline/leave/kick, duplicate check |
| **VoteService** | LIVE check, create vs update, getVoteCounts |
| **ArgumentService** | LIVE check, participant check, OBSERVER block, ownership, cursor pagination |
| **ReactionService** | LIVE check, participant check, OBSERVER block |
| **ChatService** | visibility access (PUBLIC/INVITE_ONLY/PRIVATE), ownership, send/edit/delete, cursor pagination |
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

### Rules
- **Framework:** `@SpringBootTest` + Testcontainers (real PG + MongoDB)
- **Extends `BaseIT`** — provides PostgreSQLContainer + MongoDBContainer
- **HTTP:** `MockMvc` with JWT authentication
- **Clean state:** `@BeforeEach` cleans DB via repository deleteAll
- **Naming:** same as unit tests

### BaseIT Setup

```java
@Testcontainers
public abstract class BaseIT {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Container
    static MongoDBContainer mongo = new MongoDBContainer<>("mongo:8");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("spring.mail.enabled", () -> "false");
        registry.add("app.seeder.enabled", () -> "false");
    }
}
```

### Template

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class SomeControllerIT extends BaseIT {

    @Autowired private MockMvc mockMvc;
    @Autowired private SomeRepository repository;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    private String authToken(User user) {
        return "Bearer " + jwtService.generateToken(user);
    }

    @Test
    void endpoint_scenario_expectedStatus() throws Exception {
        var user = userRepository.save(Fixture.defaultUser());
        var token = authToken(user);

        mockMvc.perform(post("/api/v1/resource")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }
}
```

### IT Coverage Per Controller

| IT Class | Endpoints Tested |
|----------|-----------------|
| **DebateControllerIT** | POST/PUT/PATCH/DELETE `/debate` — CRUD + ownership |
| **DebateQueryControllerIT** | GET `/debates`, `/debates/{id}`, participants, arguments, chat, votes — cursor params |
| **DebateSessionControllerIT** | POST start/end/cancel — lifecycle transitions |
| **DebateParticipantControllerIT** | POST join/invite/accept/decline/leave/kick |
| **DebateVoteControllerIT** | POST vote — create + update |
| **DebateActionControllerIT** | POST argument, PUT argument, POST reaction |
| **DebateChatControllerIT** | POST/PUT/DELETE chat messages |
| **DebateSyncListenerIT** | PG write → outbox event → listener → MongoDB projection verified |

## Fixture Builders

### Pattern

```java
public class SomeFixture {

    // Generic builder with sensible defaults
    public static Entity.Builder builder() {
        return Entity.builder()
                .field1("default")
                .field2(42);
    }

    // Named factory methods for common scenarios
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
| **DebateFixture** | `defaultDebate(creator)`, `withId(id, creator)`, `liveDebate(id, creator)`, `completedDebate(id, creator)`, `privateDebate(id, creator)`, `inviteOnlyDebate(id, creator)` |
| **DocumentFixture** | `sessionBuilder(debateId)`, `liveSession(debateId)`, `publicSession()`, `privateSession()`, `inviteOnlySession()`, `userEmbed()`, `participantItem()`, `participantDocument()`, `argumentItem()`, `messageItem()`, `chatDocument()`, `actionDocument()` |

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
