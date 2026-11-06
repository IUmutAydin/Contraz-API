---
name: entity-design
description: Design or modify JPA entities and relationships in user-service, debate-service, file-service, or notification-service. Use for entity fields, associations, soft deletion, identity, audit fields, or PostgreSQL schema alignment.
---

# Entity Design

## Scope
Covers every PostgreSQL service. Each owns its database (AGENTS.md rule 13) and its **own
copy of `entity/BaseEntity.java`** — four verbatim-similar copies, one per package:

| Service | Base entity |
|---------|-------------|
| user-service | `user-service/src/main/java/com/founder/userservice/entity/BaseEntity.java` |
| debate-service | `debate-service/src/main/java/com/founder/debateservice/entity/BaseEntity.java` |
| file-service | `file-service/src/main/java/com/founder/fileservice/entity/BaseEntity.java` |
| notification-service | `notification-service/src/main/java/com/founder/notificationservice/entity/BaseEntity.java` |

No shared parent artifact exists or may be created; keep the copies aligned by hand:

```java
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseEntity {
    @CreatedDate @Column(updatable = false, nullable = false)
    private Instant createdAt;
    @Column(nullable = true)
    private Instant updatedAt;
    @Column(nullable = false)
    private boolean deleted = false;
    @PreUpdate
    protected void onUpdate() { this.updatedAt = Instant.now(); }
}
```

## Non-negotiable rules (root AGENTS.md 5, 16, 22, 25)

1. **ID: `Integer` + `@GeneratedValue(strategy = GenerationType.IDENTITY)`**. No UUID PKs
   (the single UUID exception is the outbox table, keyed synchronously with Debezium),
   no configured sequences.
2. **Cross-service references are plain `Integer` columns** (rule 5) — never a
   `@ManyToOne` to another service's data:
   - `debate-service/.../entity/debate/Debate.java`: `private Integer creatorId;` with
     no `User` association; the debatable Club link is the *locally owned* projection
     club (`@ManyToOne(fetch = LAZY) Club club`, nullable).
   - `notification-service/.../entity/notification/Notification.java`:
     `Integer recipientUserId`, `Integer actorUserId` — no user rows exist locally.
   - debate `club/Club.java` keeps `creatorUserId` as a plain integer even though the
     user row is deleted by cascade elsewhere.
3. **`@OneToOne` is always `fetch = FetchType.LAZY`** (rule 25), e.g.
   `Debate.outcome` = `@OneToOne(mappedBy = "debate", cascade = ALL, orphanRemoval = true,
   fetch = LAZY)`. Declare `@ManyToOne` explicitly LAZY too — codebase convention.
4. **PG native enums**: `@Enumerated(EnumType.STRING)` + `@JdbcTypeCode(SqlTypes.NAMED_ENUM)`
   + `@Column(columnDefinition = "<pg_enum_name>")`, matching the enum type created in
   the earliest Flyway migration (debate: `V1__enums.sql`; other services: the
   migration that introduces the entity).
5. **Soft delete** through the inherited `deleted` flag; inline example pattern for
   cascade deletion by DB: `@OnDelete(action = OnDeleteAction.CASCADE)` where the
   migration declares `ON DELETE CASCADE` (user-service social + club membership FKs).
6. Lombok: `@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder` then
   `@Entity @Table(name = "snake_case_table")`; code comments are forbidden.
7. Boolean wrapper types are not used (rule 22); primitives + builders per neighbours.

## Reference anchors (copy structure, do not improvise)

| Concern | Anchor file |
|---------|-------------|
| Base contract | `debate-service/.../entity/BaseEntity.java` |
| LAZY associations + named FK + cascade | `user-service/.../entity/club/ClubMembership.java` (`@ManyToOne(fetch = LAZY, optional = false)`, `@OnDelete(action = CASCADE)`, `foreignKey = @ForeignKey(name = "fk_club_memberships_club")`) |
| Plain cross-service id | `debate-service/.../entity/debate/Debate.java` (`creatorId`), `notification-service/.../entity/notification/Notification.java` |
| Local optional FK | `Debate.club` (nullable, LAZY) |
| Native enum trio | `Debate.status/format/visibility`, `ClubMembership.role/status` |
| Inverse side with `mappedBy` | `Debate.participants`, `Debate.votes`, `Debate.outcome` |
| ManyToMany + join table | debate `Debate.tags` → `debate_tags` |
| JSONB payload | `Notification.payload` (`@JdbcTypeCode(SqlTypes.JSON)`, `columnDefinition = "jsonb"`), idempotency unique `uq_notifications_event_recipient(source_event_id, recipient_user_id)` |
| Outbox entity | `<service>/.../entity/outbox/OutboxEvent.java` (UUID id, aggregateid/aggregatetype, payloadType, payload) |

## Per-service character

| Service | Entity set | Specifics |
|---------|-----------|-----------|
| user-service | `user/User` (implements UserDetails), `role/Role`, `profile/UserProfile`, `authentication/Token + RefreshToken`, `social/FollowRelation + BlockRelation`, `club/Club + ClubMembership`, `oauth/*`, `legal/*`, `moderation/*`, `outbox/*` | intra-service relations use real FKs with `ON DELETE CASCADE` (see `db/migration/V4__clubs.sql`) |
| debate-service | `debate/*` (Debate, DebateParticipant, Vote, Tag, DebateOutcome + enums), `club/Club + ClubMembership` (local projection), `moderation/**`, `outbox/*` | mirrors user-service Club data locally; DB-level cleanup comes from event consumers, not FKs to user tables |
| file-service | `profile/ProfilePictureMetadata`, `club/ClubBannerMetadata + ClubMembershipAccess`, `FileStatus` enum, `outbox/*` | tables hold metadata only — objects live in S3-compatible storage |
| notification-service | `entity/notification/Notification`, `outbox/*` | inbox-only service; `ddl-auto=validate` posture → entity/migration must match 1:1 |

## Workflow

1. Read real neighbours in the same package first; reuse existing enums and naming.
2. Design columns, then **write a new-version Flyway migration for every schema change**
   (root rule 17; applied migrations are never retro-edited — see `flyway-migration` skill).
3. Never persist computable/derived data; that belongs in response records or events.
4. Verify with `scripts/dev.sh compile <service>` and service tests via `test-pattern`.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| Base entity copies | `user-service/src/main/java/com/founder/userservice/entity/BaseEntity.java`; `debate-service/src/main/java/com/founder/debateservice/entity/BaseEntity.java`; `file-service/src/main/java/com/founder/fileservice/entity/BaseEntity.java`; `notification-service/src/main/java/com/founder/notificationservice/entity/BaseEntity.java` |
| LAZY + cascade reference | `user-service/src/main/java/com/founder/userservice/entity/club/ClubMembership.java` |
| Plain id references | `debate-service/src/main/java/com/founder/debateservice/entity/debate/Debate.java` (`creatorId`); `notification-service/src/main/java/com/founder/notificationservice/entity/notification/Notification.java` |
| Local debate club projection | `debate-service/src/main/java/com/founder/debateservice/entity/club/Club.java`, `ClubMembership.java` |
| File metadata entities | `file-service/src/main/java/com/founder/fileservice/entity/profile/ProfilePictureMetadata.java`, `entity/club/ClubBannerMetadata.java`, `entity/club/ClubMembershipAccess.java`, `entity/FileStatus.java` |
| Outbox entities | `<service>/src/main/java/com/founder/<pkg>/entity/outbox/OutboxEvent.java` (+ `EventType.java`) in each of the four services |
| Migration anchor | `user-service/src/main/resources/db/migration/V4__clubs.sql` (`ON DELETE CASCADE` membership FKs) |
| Enum origin | `debate-service/src/main/resources/db/migration/V1__enums.sql` |
| Unique constraint anchor | `notification-service/src/main/resources/db/migration/V1__notification_inbox.sql` (`uq_notifications_event_recipient`) |
| Entity directories | `<pkg = com.founder.userservice\|debateservice\|fileservice\|notificationservice>` `entity/user\|role\|profile\|authentication\|social\|club\|oauth\|legal\|moderation` (user), `entity/debate\|club\|moderation\|outbox` (debate), `entity/profile\|club\|outbox\|FileStatus` (file), `entity/notification\|outbox` (notification) |

## Common failure modes (reject in review)

- Adding a foreign-key column or `@ManyToOne` to another service's data — cross-service
  references stay plain `Integer` (rule 5); the debate `Debate.creatorId` pattern is
  definitive.
- Wrapping booleans (`Boolean deleted`) instead of primitive `boolean` (rule 22).
- Creating a `@OneToOne` without `fetch = FetchType.LAZY` (rule 25) or accepting the
  EAGER default on `@ManyToOne` associations.
- Declaring an enum column without `@JdbcTypeCode(SqlTypes.NAMED_ENUM)` +
  matching `columnDefinition` — validation-mode services will fail startup.
- Introducing a shared BaseEntity module across services — the four local copies are the
  contract; changes are hand-mirrored.
- Unnamed FK/constraint columns — name every FK and UNIQUE constraint explicitly
  (e.g. `fk_club_memberships_club`, `uq_notifications_event_recipient`) so migrations and
  annotations stay aligned.
- Shipping entity changes without the paired Flyway migration (rule 17 flow) —
  `ddl-auto`-based fixes are forbidden.
