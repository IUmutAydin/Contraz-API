---
name: spring-boot-crud
description: Implement or modify Spring Boot CRUD behavior across the Contraz-API services. Use for controllers, request and response DTOs, services, repositories, validation, transactions, and soft-delete workflows.
---

# Spring Boot CRUD

## Scope
All server-side services (`api-gateway` has no controllers). Reference anchors:

- `debate-service/.../controller/debate/DebateController.java`
- `user-service/.../controller/club/ClubController.java`
- `notification-service/.../controller/notification/NotificationController.java`
- `debate-service/.../util/PageUtils.java`
- `file-service/.../service/profile/ProfilePictureService.java` +
  `FilePersistenceHelper.java` (TX/external-call split)
- IT reference: `user-service/src/test/java/com/founder/userservice/integration/controller/club/ClubControllerIT.java`

## Controller rules (root AGENTS.md 3, 15, 19)

1. **Thin controllers** — constructor injection via `@RequiredArgsConstructor`, no
   field `@Autowired`; controllers call services only, **never repositories**
   (rule 15), and never return entities (MapStruct mapper response records only).
2. Identity: `@AuthenticationPrincipal UserPrincipal currentUser` → `currentUser.id()`
   (`principal` shape: `record(Integer id, Collection<GrantedAuthority> authorities)` —
   see `header-auth-filter` skill). Ids in path/query parameters are always target
   domain ids, never the caller.
3. Return conventions: `200` + body for reads and complete mutations, `204` for
   content-less mutations (delete/kick/mic flows), `202` for accepted async flows
   (moderation reports use `ResponseEntity.accepted()`).
4. Validation goes on request records (`dto/request/<domain>/*` records with
   `@NotBlank`, `@Size`, `@Pattern`, `@Email`) applied with `@Valid @RequestBody`;
   paging via `@PageableDefault(sort = "createdAt", direction = DESC, size = …)` +
   `@ParameterObject` (user-service club list).
5. Swagger annotations: `@Tag(name = "...")` on the class, `@Operation` + `@Parameter`
   per method (see `DebateController`).
6. Writes with side effects live in services annotated with
   `@Transactional` imported from **`org.springframework.transaction.annotation`** —
   never jakarta (rule 19).

## Service layer conventions

- One aggregate service (`DebateService`, `ParticipantService`, `VoteService`,
  `ClubService`, `NotificationInboxService`) + helper classes for cross-cutting reads
  (`DebateServiceHelper`, `DebateDocumentHelper`).
- Domain guards throw `exception/error/<domain>` exceptions mapped to
  `BusinessErrorCodes` (see `exception-handler` skill); equality-before-permission is
  the ordering (existence → 404, permission → 403, state → 400/409).
- Soft delete = set `deleted`, keep the row, publish the store-appropriate event
  (`DebateDeletedEvent` outbox, notification rows `deleted=true`…). Hard delete only
  where the user lifecycle mandates it (user-service `DELETE /user/me` cascade).
- Listing with filters/pagination lives in query services + repositories
  (`service/query/DebateQueryService`), never in controllers.
- Event publishing uses `kafka/outbox/OutboxHelper.saveOutbox` in the same TX
  (`outbox-sync` skill).

## Data-flow pattern choice (decide before writing the service)

| Pattern | Akış | Apply when |
|---------|------|-----------|
| **PG-First** | Write → PG + Outbox → Debezium → Kafka → consumer projection | everything rooted in PG entities (debate, participant, vote, club, membership, file metadata, notification inbox) |
| **Mongo-First** | Write → MongoDB directly | debate Argument + Chat only |
| **Redis-First** | Write → Redis (LIVE) → flush at lifecycle | reactions only (SEAL + flush) |
| **Read** | GET → Redis → miss → Mongo aggregation (→ PG/derived fallbacks per service) | all read endpoints |

Mixed flows (half-PG writes for a Mongo-first aggregate) are defects — pick one
pattern per aggregate and keep writes inside its store.

## DTO + paging checklist

- Request records may nest settings (`DebateCreateRequest.Settings`) and map via
  dedicated `toEntity(...)` overloads (see `DebateMapper`); patch and full updates are
  separate methods.
- Paged endpoints return Spring `Page<T>` or service page responses; Mongo-backed pages
  use `PageUtils.queryPage(mongoTemplate, query, clazz, pageable)` (count+slice) or
  `PageUtils.slice(items, pageable)` for in-memory lists.
- Long lists that grow unbounded use keyset cursors instead of offsets — notification
  inbox (`list/sync` with `before`/`after` + `limit` 1-50) is the reference.
- `unread-count` style aggregates are one value responses, not wrapped pages.

## File-service special case

External S3 HTTP never runs inside `@Transactional`: DB mutations are isolated in
`FilePersistenceHelper`, S3 presign/HEAD/delete stays outside TX, no `@Lazy`
self-injection (per `file-service/AGENTS.md`). See `s3-presigned-upload` skill.

## Tests (see test-pattern skill)

- Unit: service methods with mocked repositories; assert orchestration + event records.
- IT: every endpoint + permission/error matrix (`ClubControllerIT` covers owner,
  moderator, member, kicked, blocked, guest paths); integration failures assert exact
  `BusinessErrorCodes` codes.
- Run: `scripts/dev.sh test-unit <service>` → `test-it <service>` → `test <service>`.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| Debate controllers | `debate-service/src/main/java/com/founder/debateservice/controller/debate/` — `DebateController.java`, `DebateParticipantController.java`, `DebateVoteController.java`, `DebateActionController.java`, `DebateChatController.java`, `DebateSessionController.java`, `DebateModerationController.java`, `VoiceController.java`; `controller/presence/PresenceController.java` |
| user controllers | `user-service/src/main/java/com/founder/userservice/controller/` — `club/ClubController.java`, `user/UserController.java`, `profile/{ProfileController,UserProfileController}.java`, `social/SocialGraphController.java`, `authentication/AuthenticationController.java`, `legal/`, `moderation/`, `oauth/` |
| notification controller | `notification-service/src/main/java/com/founder/notificationservice/controller/notification/NotificationController.java` |
| file controllers | `file-service/src/main/java/com/founder/fileservice/controller/profile/ProfilePictureController.java`, `controller/club/ClubBannerController.java` |
| DTO convention | records under `<pkg>/dto/request/<domain>/` (validation) and `dto/response/<domain>/` (`@Builder`) |
| Paging utility | `debate-service/src/main/java/com/founder/debateservice/util/PageUtils.java` |
| Query service reference | `debate-service/src/main/java/com/founder/debateservice/service/query/DebateQueryService.java` |
| Services | `debate-service/.../service/core/{debate,participant,vote,club,tag}/`, `service/document/`, `user-service/.../service/{club,user,profile,social,authentication,email,legal,moderation,oauth}/`, `notification-service/.../service/notification/NotificationInboxService.java` |
| IT references | `user-service/src/test/java/com/founder/userservice/integration/controller/club/ClubControllerIT.java`, `integration/controller/authentication/AuthenticationControllerIT.java`; `notification-service/src/test/.../integration/controller/notification/NotificationControllerIT.java` |
| Transactions | `@Transactional` from `org.springframework.transaction.annotation` — audit any new service with `grep` before review |

Notification inbox endpoint shape (reference for cursor APIs):
`GET /notifications` (`before`, `limit`, `unreadOnly`, `category`, `type`),
`GET /notifications/sync?after=&before=&limit=`, `GET /notifications/unread-count`,
`PATCH /notifications/{id}/read`, `POST /notifications/read-all?through=`,
`DELETE /notifications`, `DELETE /notifications/{id}`.

## Common failure modes (reject in review)

- Doing repository work in controllers or mapping entities into responses — thin
  controller + MapStruct response records only (rule 15).
- Accepting the caller id from a path/query parameter for the acting user —
  `@AuthenticationPrincipal UserPrincipal.currentUser.id()` is the identity source.
- `@Transactional` imported from jakarta instead of
  `org.springframework.transaction.annotation` (rule 19).
- Hard/soft delete confusion — soft delete via `deleted` for content rows; user hard
  delete cascades are explicit user-service behaviors only.
- Mixed store writes (PG entity + Mongo document in one flow) that no data-flow-pattern
  row justifies — pick one pattern from the table per aggregate.
- Returning Spring `Page` for read models whose contract is cursor-based
  (notification inbox), or vice versa (debate list).
- Adding validation on the service layer only — request record annotations +
  `@Valid` are the contract boundary (validation band errors otherwise leak as
  `INVALID_REQUEST`).
- Skipping response-shaped metrics: `204`/`202` semantics become owner decisions like
  `ResponseEntity.accepted()` for moderation reports.
