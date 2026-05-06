---
name: test-pattern
description: Write unit and integration tests following project test conventions with Mockito, Testcontainers, and fixture builders
---

## When to use
When you need to write unit tests (`*Test.java`) or integration tests (`*IT.java`) for any service.

## Test Structure Per Service

### user-service (`com.founder.userservice`)
```
src/test/java/.../userservice/
├── unit/
│   ├── service/
│   │   ├── AuthenticationServiceTest.java
│   │   ├── UserServiceTest.java
│   │   └── JwtServiceTest.java
│   └── mapper/
│       └── UserMapperTest.java
└── integration/
    └── controller/
        ├── AuthenticationControllerIT.java
        └── UserControllerIT.java
```

### debate-service (`com.founder.debateapp`)
```
src/test/java/.../debateapp/
├── unit/
│   ├── service/
│   │   ├── DebateServiceTest.java
│   │   ├── ParticipantServiceTest.java
│   │   ├── VoteServiceTest.java
│   │   ├── ArgumentServiceTest.java
│   │   ├── ChatServiceTest.java
│   │   ├── ReactionServiceTest.java
│   │   ├── DebateCacheServiceTest.java
│   │   ├── UserProfileCacheServiceTest.java
│   │   ├── PresenceServiceTest.java
│   │   ├── OutboxHelperTest.java
│   │   └── OutboxProcessorTest.java
│   └── mapper/
│       └── DocumentMapperTest.java
└── integration/
    └── controller/
        ├── DebateControllerIT.java
        ├── DebateParticipantControllerIT.java
        ├── DebateVoteControllerIT.java
        ├── DebateChatControllerIT.java
        └── PresenceControllerIT.java
```

---

## Unit Tests (`*Test.java`)

### Rules
- **Framework:** JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`)
- **No DB:** All repositories are `@Mock`, no Spring context
- **Naming:** `methodName_scenario_expectedBehavior`
- **AAA pattern:** `// Given`, `// When`, `// Then`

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

### What to Mock

| Layer | Mock Strategy |
|-------|--------------|
| JPA Repository | `@Mock` — return entities/Optional |
| MongoTemplate Repository | `@Mock` — return document lists |
| Mapper (MapStruct) | `@Mock` — return mock DTOs |
| OutboxHelper | `@Mock` — verify `publishAndSave()` called |
| RedisTemplate | `@Mock` — return cached values |

---

## Integration Tests (`*IT.java`)

### Architecture

```
MockMvc HTTP request
    → HeaderAuthFilter (reads X-User-* headers)
    → Controller → Service → PG / MongoDB / Redis
```

**Key difference from monolith:** No JWT in IT. Tests set headers directly (X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret).

### user-service BaseIT

Containers: **PostgreSQL only** (no MongoDB, no Redis)

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIT {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("user_db_test");
    static { postgres.start(); }

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected JdbcTemplate jdbcTemplate;
    @Autowired protected UserRepository userRepository;
    @Autowired protected RoleRepository roleRepository;
    @Autowired protected PasswordEncoder passwordEncoder;

    @Value("${gateway.secret}")
    protected String gatewaySecret;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @BeforeEach
    void cleanDatabase() {
        jdbcTemplate.execute(
            "TRUNCATE TABLE tokens, user_profiles, user_role, users RESTART IDENTITY CASCADE"
        );
        jdbcTemplate.execute(
            "INSERT INTO role (name, created_at, deleted) VALUES ('USER', NOW(), false) ON CONFLICT DO NOTHING"
        );
    }

    protected HttpHeaders authHeaders(Integer userId, String email, String roles) {
        var headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", gatewaySecret);
        headers.set("X-User-Id", String.valueOf(userId));
        headers.set("X-User-Email", email);
        headers.set("X-User-Roles", roles);
        return headers;
    }
}
```

### debate-service BaseIT

Containers: **PostgreSQL + MongoDB + Redis**

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIT {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine")
            .withDatabaseName("debate_db_test");
    static MongoDBContainer mongo = new MongoDBContainer("mongo:8");
    static GenericContainer<?> redis = new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    static { postgres.start(); mongo.start(); redis.start(); }

    @Autowired protected MockMvc mockMvc;
    @Autowired protected ObjectMapper objectMapper;
    @Autowired protected JdbcTemplate jdbcTemplate;
    @Autowired protected MongoTemplate mongoTemplate;
    @Autowired protected DebateRepository debateRepository;
    @Autowired protected PasswordEncoder passwordEncoder;

    @Value("${gateway.secret}")
    protected String gatewaySecret;

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.data.mongodb.uri", mongo::getReplicaSetUrl);
        registry.add("spring.data.redis.host", redis::getHost);
        registry.add("spring.data.redis.port", () -> redis.getFirstMappedPort());
    }

    @BeforeEach
    void cleanDatabases() {
        mongoTemplate.getDb().drop();
        jdbcTemplate.execute(
            "TRUNCATE TABLE debate_outcomes, votes, debate_participants, " +
            "debate_tags, debates, outbox_events RESTART IDENTITY CASCADE"
        );
    }

    protected HttpHeaders authHeaders(Integer userId, String email, String roles) {
        var headers = new HttpHeaders();
        headers.set("X-Gateway-Secret", gatewaySecret);
        headers.set("X-User-Id", String.valueOf(userId));
        headers.set("X-User-Email", email);
        headers.set("X-User-Roles", roles);
        return headers;
    }
}
```

### Controller IT Template

```java
class SomeControllerIT extends BaseIT {

    @Test
    void create_withValidRequest_returns200() throws Exception {
        // Given
        var headers = authHeaders(1, "test@test.com", "USER");
        var request = new SomeCreateRequest("value");

        // When / Then
        mockMvc.perform(post("/debate")
                        .headers(headers)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());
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

---

## Run Commands

```bash
# user-service
cd user-service && ./mvnw.cmd test -Dtest="!*IT"           # Unit tests only
cd user-service && ./mvnw.cmd test -Dtest="*IT"             # Integration tests only
cd user-service && ./mvnw.cmd test                           # All tests

# debate-service
cd debate-service && ./mvnw.cmd test -Dtest="!*IT"          # Unit tests only
cd debate-service && ./mvnw.cmd test -Dtest="*IT"            # Integration tests only
cd debate-service && ./mvnw.cmd test                          # All tests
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
| Use `SyncTaskExecutor` for deterministic async | Use `Thread.sleep()` |
| Set X-Gateway-Secret + X-User-* headers | Use JWT in IT (HeaderAuthFilter pattern) |
| Use `@ActiveProfiles("test")` on IT classes | Rely on dev profile in tests |
| Use `TRUNCATE ... CASCADE` for PG cleanup | Use `repository.deleteAll()` (FK issues) |
