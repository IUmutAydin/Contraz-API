---
name: mapstruct-mapper
description: Create or update MapStruct mappings among request records, entities, MongoDB documents, Redis cache DTOs, events, and response records. Use whenever project data is converted between layers.
---

# MapStruct Mapper

## Mapper layer inventory (verified paths)

| Mapper | Long path | Purpose |
|--------|-----------|---------|
| `mapper/debate/DebateMapper.java` | `debate-service/src/main/java/com/founder/debateservice/mapper/debate/DebateMapper.java` | request→entity + entity→response (`DebateDetailResponse`, `ParticipantResponse`, `VoteCountResponse`…) |
| `mapper/document/DocumentMapper.java` | `.../mapper/document/DocumentMapper.java` | events/`UserProfileDocument` ↔ Mongo projection + `UserEmbed` + response records |
| `mapper/cache/CacheMapper.java` | `.../mapper/cache/CacheMapper.java` | lifecycle events ↔ Redis `LiveDebateDocument` / `LiveParticipantDocument` |
| `mapper/websocket/WsMapper.java` | `.../mapper/websocket/WsMapper.java` | events → `WsSessionPayload` / `WsVotePayload` |
| `mapper/livekit/VoiceAttributesMapper.java` | `.../mapper/livekit/VoiceAttributesMapper.java` | `VoiceAttributesState` → `cz.*` LiveKit attribute map (`default` method) |
| `mapper/event/EventMapper.java` | `user-service/src/main/java/com/founder/userservice/mapper/event/EventMapper.java` | entities → `user.events` / `social.events` records |
| `mapper/event/NotificationEventMapper.java` | `notification-service/src/main/java/com/founder/notificationservice/mapper/event/NotificationEventMapper.java` | **plain `@Component`**, not MapStruct — switch on `NotificationType` to typed outbox events |
| debate extras | `mapper/presence/PresenceMapper.java`, `mapper/social/SocialRelationMapper.java`, `mapper/vote/*`, `mapper/event/*` | narrower domain conversions |
| user-service club/profile | `mapper/club/*`, `mapper/profile/*`, `mapper/user/UserMapper.java`, `mapper/oauth/*`, `mapper/moderation/*` | DTO/event ↔ entity |

## Annotation template (no shared @MapperConfig exists anywhere)

Every mapper declares its own settings; there is **no** `@MapperConfig` class in the
repository. Copy verbatim, adjust only the NVPMS when a patch method exists:

```java
@Mapper(componentModel = "spring",
        nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
        unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface DebateMapper {
}
```

All services use `componentModel = "spring"` so mappers inject like normal beans.

## Layer rules

1. **Layer set**: request→entity, entity→response (response records are `@Builder`),
   event→document (Mongo projection), event→cache (Redis documents), event→response
   (WS payloads / token payloads), document→response.
2. **Update methods use `@MappingTarget`** and come in full/patch pairs:
   `DebateMapper.updateFromRequest(...)` + `patchFromRequest(...)` with
   `NullValuePropertyMappingStrategy.IGNORE`. Never reuse `toEntity` for updates.
3. **Immutable/service-set fields are ignored** in mappings — `id`, audit fields,
   `status`, `startedAt/endedAt`, ownership (`creatorId`), collections
   (`tags`, `participants`, `votes`, `outcome`, `club`). `DebateMapper.toEntity(...)`
   shows the exact ignore list; copy that shape for new request mappings.
4. Responses/events are records mapped naturally; **conversion helpers in services to
   response records are forbidden** (root rule 6). Derived values (counts, `myReaction`,
   club info) arrive as extra mapper parameters
   (`DocumentMapper.toListResponse(doc, participantCount, sideCount)`).
5. Same-target overloads are normal: `toUserEmbed(...)` per event type,
   `CacheMapper.toLiveDebateDocument(DebateStartedEvent)` +
   `toLiveDebateDocument(DebateUpdatedEvent)` + `updateLiveDebateDocument(... @MappingTarget)`.
6. Rename/flatten with explicit `@Mapping(source/target)`; multi-hop reads use nested
   expressions (`profile.bio` style path sources are preferred over Java expressions).
7. Expression mappings only for identity strings
   (`@Mapping(target = "id", expression = "java(debateId + \":\" + userId)")`) — keep
   them short and side-effect free.
8. `default` methods allowed for genuinely non-MapStatistical work
   (e.g. `VoiceAttributesMapper.toAttributes`, `EventMapper.toUserDeactivatedEvent(Integer)`).

## When a plain @Component replaces MapStruct

`NotificationEventMapper` proves the rule: runtime switches over many targets with
ObjectNode building cannot be expressed declaratively — a `@Component` mapper is
acceptable when MapStruct cannot express the transformation. Keep the mapper naming and
place it in the same `mapper/<layer>/` package.

## Adding a mapper/method — checklist

1. Place in the layer package; naming `toEntity` / `updateFromRequest` /
   `patchFromRequest` / `toResponse` / `toXxxEvent` / `toUserEmbed`.
2. If an event record gains fields, update the consumer-side mappers in the same change
   (event payload enrichment, rule 23).
3. Controllers and repositories stay mapping-free; services return finished response
   records.
4. Never map `@Builder` records via setters remapping in code — extend the mapper.

## Tests

Plain JUnit per mapper: `Mappers.getMapper(...)` style or Spring-impl instantiation;
assert every converted field of the record. Reference:
`debate-service/src/test/java/com/founder/debateservice/unit/mapper/websocket/WsMapperTest.java`
(`method_scenario_expectedBehavior` naming). Build/run via `scripts/dev.sh`
(`test-unit <service>`; mapper ITs not required).

## Anchor index (exact paths)

| Mapper | Path |
|--------|------|
| DebateMapper | `debate-service/src/main/java/com/founder/debateservice/mapper/debate/DebateMapper.java` |
| DocumentMapper | `debate-service/src/main/java/com/founder/debateservice/mapper/document/DocumentMapper.java` |
| CacheMapper | `debate-service/src/main/java/com/founder/debateservice/mapper/cache/CacheMapper.java` |
| Presence / social / vote / event mappers | `debate-service/.../mapper/presence/PresenceMapper.java`, `mapper/social/SocialRelationMapper.java`, `mapper/vote/`, `mapper/event/` |
| WsMapper | `debate-service/src/main/java/com/founder/debateservice/mapper/websocket/WsMapper.java` |
| VoiceAttributesMapper | `debate-service/src/main/java/com/founder/debateservice/mapper/livekit/VoiceAttributesMapper.java` |
| user-service EventMapper | `user-service/src/main/java/com/founder/userservice/mapper/event/EventMapper.java` |
| user-service others | `user-service/src/main/java/com/founder/userservice/mapper/` — `club/`, `profile/`, `user/`, `oauth/`, `moderation/` |
| notification mappers | `notification-service/src/main/java/com/founder/notificationservice/mapper/event/NotificationEventMapper.java` (plain `@Component`), `mapper/notification/NotificationMapper.java`, `NotificationResponseMapper.java` |
| Mapper unit tests | `debate-service/src/test/java/com/founder/debateservice/unit/mapper/` (WsMapperTest + siblings), `notification-service/src/test/.../unit/mapper/` |
| file-service | DTO↔entity/value-object mapping happens inline in `service/` records (no dedicated mapper packages) — check real files before assuming a mapper exists |

## Common failure modes (reject in review)

- Introducing a shared `@MapperConfig`/`@Context`-based config class — none exists;
  every mapper self-declares (rule in the skill header, verified against all mapper files).
- Hand-written `to...Response` conversion methods in services or controllers instead of
  extending the mapper (rule 6).
- Mapping update requests with a fresh `toEntity(...)` + setters — use the
  `@MappingTarget` update/patch pair with `NullValuePropertyMappingStrategy.IGNORE`.
- Mapping service-set fields (id, status, ownership, audit) instead of `ignore = true`
  in the request→entity mappings (`DebateMapper` shows the ignore list).
- Embedding derived values (counts, reactions) into response records through service
  post-processing — pass them as extra mapper parameters.
- Slipping annotation-based `expression` mapping into stateful or multi-line logic —
  move it into `default` methods (`VoiceAttributesMapper` style).
