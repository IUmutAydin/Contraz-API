---
name: livekit-voice
description: Implement or modify debate-service LiveKit voice flows — token + mic-management REST endpoints, room lifecycle via debate.events consumer, attributes, and speaker capacity. Use for voice token, mic, hand-raise, mute, or room provision changes.
---

# LiveKit Voice

## Scope
debate-service only. Split architecture (root AGENTS.md rule 28): token + mic
management over REST, real audio over the LiveKit SFU. Verified anchors:

- `debate-service/src/main/java/com/founder/debateservice/controller/debate/VoiceController.java`
- `service/livekit/` — `VoiceService.java` (mic + orchestration), `LiveKitTokenService.java`
  (JWT), `LiveKitRoomService.java` (room create), `VoiceStateService.java`,
  `VoiceAttributesState.java`, `VoiceRoomSettings.java`, `VoiceSpeakerSnapshot.java`
- `config/LiveKitConfig.java` + `properties/LiveKitProperties.java`
- `mapper/livekit/VoiceAttributesMapper.java` (`cz.*` attribute keys)
- `kafka/consumer/voice/DebateVoiceConsumer.java` (group `debate-livekit-sync`)
- test fake `src/test/java/.../config/TestLiveKitConfig.java`
- contracts: `docs/operations/livekit/contract/permissions.md`,
  `docs/operations/livekit/contract/attributes.md`, plus
  `docs/operations/livekit/runbook/operations.md` and `server/sfu-vm.md`

## REST endpoints (VoiceController)

| Method | Path | Permission rule |
|--------|------|-----------------|
| POST | `/debates/{id}/voice/token` | accepted debate participant → `VoiceTokenResponse` |
| POST | `/debates/{id}/voice/token/refresh` | same participant; token re-issued with current state |
| POST | `/debates/{id}/mic/grant` | CREATOR/MODERATOR grants mic to participant (`MicGrantRequest.userId`; OBSERVER needs this moderator grant to speak) |
| POST | `/debates/{id}/mic/revoke` | CREATOR/MODERATOR |
| POST | `/debates/{id}/mic/request` | ACCEPTED participant raises hand (OBSERVER dahil — observer mic izni Rule 28 moderatör grant'i ile) |
| POST | `/debates/{id}/voice/hand/lower` | self lowers hand |
| POST | `/debates/{id}/voice/hand/{userId}/clear` | CREATOR/MODERATOR clears another participant's hand |
| POST | `/debates/{id}/mic/team` | grant mic to a whole side (`MicTeamRequest.side`: FOR/AGAINST) |
| POST | `/debates/{id}/mic/mute-all` | mutes everyone except moderators |
| POST | `/debates/{id}/mic/grant-all` | grants mic to everyone except moderators |

All mutating endpoints return `204`; identity from
`@AuthenticationPrincipal UserPrincipal` (`currentUser.id()`).

## State, attributes and tokens

- `VoiceStateService` holds `VoiceAttributesState` — role, side, mic, micBy, micAt,
  hand, handAt, budget, budgetLeft, track. Every state change is embedded into
  LiveKit metadata through `VoiceAttributesMapper.toAttributes(state)`:

  | Key | Value |
  |-----|-------|
  | `cz.v` | schema version `"1"` |
  | `cz.role`, `cz.side` | PARTICIPANT role, side |
  | `cz.mic` | `GRANTED` / `REVOKED` |
  | `cz.micBy`, `cz.micAt` | granting user, epoch seconds (unix saniye — `Instant.now().getEpochSecond()`) |
  | `cz.hand`, `cz.handAt` | `"1"` / `"0"`, epoch seconds (`0` lower'da) |
  | `cz.budget`, `cz.budgetLeft`, `cz.track` | mic budget bookkeeping |
- `LiveKitTokenService` builds the join JWT from `LiveKitProperties`
  (`apiUrl`, `apiKey`, `apiSecret`) embedding participant identity + current mic
  permission; `VoiceService.refreshToken` re-embeds current state.
- Room provisioning: `LiveKitRoomService.createRoom` with `VoiceRoomSettings`;
  **speaker capacity `maxSpeakers = 10`** set via `LIVEKIT_MAX_SPEAKERS`
  (`LiveKitProperties`), guarded in code by
  `VOICE_SPEAKER_CAPACITY_REACHED(452)`.

## Room lifecycle — driven by debate.events only

`DebateVoiceConsumer` (topic `debate.events`, group `debate-livekit-sync`) creates the
room on the STARTED lifecycle event and closes/deletes rooms on COMPLETED / CANCELLED /
DEPLETED events. No service calls another service for voice (rule 27 — no inter-service
REST); audio traffic never enters this codebase (SFU only).

## Error codes (debate band 450s — exception/handler/BusinessErrorCodes.java)

| Code | Enum | HTTP |
|------|------|------|
| 450 | `VOICE_PROVIDER_UNAVAILABLE` | 503 `SERVICE_UNAVAILABLE` |
| 451 | `VOICE_ACTION_FORBIDDEN` | 403 `FORBIDDEN` |
| 452 | `VOICE_SPEAKER_CAPACITY_REACHED` | 409 `CONFLICT` |

Provider/connection failures map to 450 — never leak 500s from the OkHttp layer.

## Rules

1. All state mutations run through `VoiceService`; controllers (and any future caller)
   never touch room state, attributes, or keys directly.
2. External LiveKit HTTP is short-lived OkHttp in `config/LiveKitConfig.java`
   (2s connect, 5s read/write timeouts, 8-connection pool, `retryOnConnectionFailure(false)`)
   — keep provider errors bounded and mapped.
3. OBSERVER mic access requires an explicit moderator grant (rule 28); the check lives
   in `VoiceService`, not the controller layer.
4. Contracts (`permissions.md`, `attributes.md`) change together with
   `VoiceAttributesMapper` constants — keep the doc owner in the loop.
5. Tests: unit tests per `VoiceService` rule; integration tests inject
   `TestLiveKitConfig` (fake `RoomServiceClient`); run via
   `scripts/dev.sh test-pattern "*Voice*" --service debate-service` (full flow with
   `KafkaBaseIT`-based voice consumer ITs, see `test-pattern` skill).

## Anchor index (exact paths, `debate-service/src/main/java/com/founder/debateservice/`)

| Item | Path |
|------|------|
| Controller | `<a>/controller/debate/VoiceController.java` |
| Voice services | `<a>/service/livekit/` — `VoiceService.java`, `LiveKitTokenService.java`, `LiveKitRoomService.java`, `VoiceStateService.java`, `VoiceAttributesState.java`, `VoiceRoomSettings.java`, `VoiceSpeakerSnapshot.java` |
| Properties/config | `<a>/properties/LiveKitProperties.java`, `<a>/config/LiveKitConfig.java` (OkHttp + `@EnableConfigurationProperties(LiveKitProperties.class)`) |
| Attributes mapper | `<a>/mapper/livekit/VoiceAttributesMapper.java` |
| Event consumer | `<a>/kafka/consumer/voice/DebateVoiceConsumer.java` (`debate-livekit-sync`) |
| Error codes | `<a>/exception/handler/BusinessErrorCodes.java` (450–452) + `exception/error/voice/` |
| Test double | `debate-service/src/test/java/com/founder/debateservice/config/TestLiveKitConfig.java`; unit suites under `src/test/java/com/founder/debateservice/unit/service/livekit/` |
| Contracts | `docs/operations/livekit/contract/permissions.md`, `docs/operations/livekit/contract/attributes.md`, `docs/operations/livekit/README.md`, `docs/operations/livekit/runbook/operations.md`, `docs/operations/livekit/server/sfu-vm.md` |

## Common failure modes (reject in review)

- Touching LiveKit room/participant state outside `VoiceService`/`VoiceStateService` —
  all mutations flow through the service layer and end up in `cz.*` attributes.
- Letting provider failures map to 500s — connect/read/write timeouts in
  `config/LiveKitConfig.java` surface as `VOICE_PROVIDER_UNAVAILABLE(450)`.
- Granting mic to OBSERVER participants without an explicit moderator permission grant
  (rule 28; team/grant operations exclude moderators per the mute-all/grant-all rules).
- Skipping the speaker-capacity guard when adding voice entry points —
  `maxSpeakers = 10` via `LIVEKIT_MAX_SPEAKERS` plus code-level 452 must stay in sync.
- Changing `VoiceAttributesMapper` keys without updating
  `docs/operations/livekit/contract/attributes.md` (and the `cz.v` schema version
  decision that goes with it).
- Drive-by REST routing between services for voice orchestration (rule 27) — the
  lifecycle rides `debate.events` (`DebateVoiceConsumer`), nothing else.
