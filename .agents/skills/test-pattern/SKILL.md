---
name: test-pattern
description: Add or update unit, integration, Kafka, MongoDB, Redis, security, mapper, and controller tests. Use whenever production behavior changes, a regression is fixed, or test coverage is requested.
---

# Test Pattern

## Naming and ownership

- Method names: `method_scenario_expectedBehavior` — real examples:
  `debateStarted_createsBatchNotificationsFromTypedHandler`,
  `malformedEvent_goesToDeadLetterTopicAndFollowingJoinRequestIsProcessed`,
  `replayedEvent_createsNotificationOnlyOnce`
  (`notification-service/.../integration/kafka/notification/NotificationKafkaConsumerIT.java`),
  `WsMapperTest` method style for mapper conversions
  (`debate-service/.../unit/mapper/websocket/WsMapperTest.java`).
- Classes end in `Test` (unit) or `IT` (integration); packages mirror main under
  `src/test/java/.../unit/<layer>` and `.../integration/<layer>`.
- Subagent rule: only `test-writer` modifies `src/test`. Every run command goes through
  `scripts/dev.sh`: `compile`, `test`, `test-unit`, `test-it`,
  `test-pattern "<pattern>" --service <svc>`, `test-compile`, `package`, `package-verify`.
  Never call Maven directly.

## Unit tests

- Pure JUnit 5 + Mockito (`@ExtendWith(MockitoExtension.class)`) + AssertJ — **no Spring
  context**, no containers.
- Build request/event fixtures directly from the records; stub every repository/
  consumer dependency; verify orchestration and outbox/event records.

## Per-service integration infrastructure (verified)

| Service | Base classes (`src/test/java/.../config/`) | Containers | Behavior flags |
|---------|---------------------------------------------|------------|----------------|
| debate-service | `BaseIT`, `KafkaBaseIT` | `PostgresTestContainer`, `MongoTestContainer`, `RedisTestContainer`, `KafkaTestContainer` | `BaseIT` imports `TestKafkaConfig` + `TestLiveKitConfig`, `spring.kafka.listener.auto-startup=false`; `KafkaBaseIT` imports `RealKafkaConfig` + `@DirtiesContext(AFTER_CLASS)` |
| user-service | `BaseIT` | `PostgresTestContainer` (PG), Kafka via Testcontainers when used | `TestResendConfig` mock RestClient, `TestKafkaConfig` NoOp producer; listeners not auto-started |
| file-service | `BaseIT` | PG + `MinioTestContainer` (pinned ARM64-capable `ghcr.io/coollabsio/minio` image) | real MinIO round-trips (`ProfilePictureControllerIT`, `ClubBannerControllerIT`) |
| notification-service | `BaseIT`, `KafkaBaseIT` | PG + `KafkaTestContainer` | `KafkaTestConfiguration` + **real listeners on** for Kafka ITs |

Singleton container pattern: static singletons (`getInstance()` per container class),
property wiring through `@DynamicPropertySource` — mock none of it inside tests.
`BaseIT` per-test cleanup: `TRUNCATE TABLE ... RESTART IDENTITY CASCADE` (including
`outbox_events` + all domain tables) and dropping non-system Mongo collections. New
tables must be added to those cleanup statements by the test owner.

## Test doubles (`src/test/java/.../config/`)

| Config | Swaps | Used by |
|--------|-------|---------|
| `TestKafkaConfig.java` | NoOp `KafkaTemplate`, listener auto-off | store/base ITs, unit-ish flows |
| `RealKafkaConfig.java` | real producer over Testcontainers (consumer side real) | debate `KafkaBaseIT` |
| `TestLiveKitConfig.java` | fake `RoomServiceClient` | any voice-related IT |
| `TestResendConfig.java` | mocked Resend `RestClient` | user-service auth/email ITs |

## Security headers in ITs (no JWT downstream)

MockMvc request setters carry the gateway contract directly:

```java
.header("X-Gateway-Secret", GATEWAY_SECRET)   // constant in BaseIT
.header("X-User-Id", "7")
.header("X-User-Roles", "ROLE_ADMIN")
```

Unauthenticated requests assert the canonical security body with the service-generic
`AUTHENTICATION_REQUIRED` code (395 user, 495 debate, 595 file, 695 notification; bands
in the `exception-handler` skill). Never fake Authorization headers in service ITs.

## Async assertions (Awaitility everywhere)

Any consumer, scheduler, timer, or outbox-driven effect asserts with
`await().atMost(30, SECONDS).untilAsserted(() -> { ... })` — never `Thread.sleep`, never
manual polling loops. Reference consumers: `DebateLifecycleIT` (lifecycle + depletion
timers), the notification Kafka IT above (inbox writes + DLT + outbox rows).

## Kafka/DLT test pattern (mandatory shape for new consumers)

1. Publish a malformed record (poison) on the topic with correct headers.
2. Publish a valid record on the same topic.
3. Awaitility: the valid record commits its side effect (partition not poisoned).
4. DLT content proof: open a throwaway `KafkaConsumer` (fresh `dlt-test-<uuid>` group,
   `auto.offset.reset=earliest`, byte deserializers), subscribe `<topic>.DLT`, assert
   the exact malformed bytes/key.
5. Idempotency proof: republish the same `__EventId__` → one stored row only
   (`replayedEvent_createsNotificationOnlyOnce`).

## Redis/Mongo/REST IT idioms

- Redis state asserts via the shared `RedisTemplate<String, Object>` (string-serialized
  keys) or Redis OM query repositories.
- Mongo asserts via injected `MongoTemplate`/repositories; collections dropped by the
  base class.
- REST flows: `mockMvc` against a real servlet context, `jsonPath` assertions on the
  canonical response bodies, exact business codes (`436`, `452`, `301`…).

## House rules

1. Unit tests cover every forced branch; ITs cover the endpoint matrix including
   security bands and validation.
2. Tests stay in sync with response/event records: when an event gains enrichment
   fields (rule 23), assert the new fields in the consumer IT.
3. Test-only configs live in `src/test/java/.../config/` — production configs are never
   bent for tests.
4. Suggested run order: `scripts/dev.sh test-unit <svc>` → `scripts/dev.sh test-it <svc>`
   → full `scripts/dev.sh test <service>`; CI parity uses `package-verify`.

## Common failure modes (reject in review)

- `Thread.sleep` / manual loops instead of Awaitility `untilAsserted` for any async
  consumer/scheduler/timer assertion.
- Running Maven directly or inventing commands — everything routes through
  `scripts/dev.sh` (verified subcommands: `compile`, `test`, `test-unit`, `test-it`,
  `test-pattern "<pattern>" --service <svc>`, `test-compile`, `package`, `package-verify`).
- Faking downstream auth with `Authorization` headers in service ITs — service ITs speak
  the gateway-header contract only (JWT parsing lives at the gateway).
- Spinning one-off containers per test instead of the singleton `config/*TestContainer`
  pattern (startup cost and port flake guarantee failures).
- Unit tests that boot a Spring context — `SpringBootTest` belongs to ITn classes.
- Forgetting the truncate list when a new PG table ships — new tables join
  `BaseIT.cleanDatabase` / KafkaBaseIT cleanup declarations.
- Renaming test methods away from `method_scenario_expectedBehavior` — the names are
  pattern-searchable contract labels (`scripts/dev.sh test-pattern *ReactionCache*`).
- Deleting or "temporarily" skipping existing tests when behavior changes — update the
  assertions instead.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| debate infra | `debate-service/src/test/java/com/founder/debateservice/config/` — `BaseIT.java`, `KafkaBaseIT.java`, `PostgresTestContainer.java`, `MongoTestContainer.java`, `RedisTestContainer.java`, `KafkaTestContainer.java`, `TestKafkaConfig.java`, `RealKafkaConfig.java`, `TestLiveKitConfig.java` |
| user infra | `user-service/src/test/java/com/founder/userservice/config/` — `BaseIT.java`, `PostgresTestContainer.java`, `TestResendConfig.java`, `TestKafkaConfig.java` (+ `application-test.yml` under `src/test/resources`) |
| file infra | `file-service/src/test/java/com/founder/fileservice/config/` — `BaseIT.java`, `PostgresTestContainer.java`, `MinioTestContainer.java`, `TestKafkaConfig.java` |
| notification infra | `notification-service/src/test/java/com/founder/notificationservice/config/` — `BaseIT.java`, `KafkaBaseIT.java`, `KafkaTestContainer.java`, `PostgresTestContainer.java`, `KafkaTestConfiguration.java`, `TestKafkaConfig.java` |
| Kafka/DLT reference | `notification-service/src/test/java/com/founder/notificationservice/integration/kafka/notification/NotificationKafkaConsumerIT.java` |
| Debate async reference | `debate-service/src/test/java/com/founder/debateservice/integration/workflow/DebateLifecycleIT.java` |
| Controller IT references | `user-service/.../integration/{ClubControllerIT,AuthenticationControllerIT,UserControllerIT,ProfileControllerIT}.java`, `notification-service/.../integration/controller/notification/NotificationControllerIT.java` |
| Mapper unit reference | `debate-service/.../unit/mapper/websocket/WsMapperTest.java` |
| Run commands | `scripts/dev.sh` (`compile\|test\|test-unit\|test-it\|test-pattern\|test-compile\|package\|package-verify`) — the only test entry point |
