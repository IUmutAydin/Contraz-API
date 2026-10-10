# Exception Contract ve Business Error Code Roadmap'i

## Durum

- Uygulandı.
- Hata mesajları yalnızca ilgili servis `BusinessErrorCodes` enum'undan gelir.
- Client'a parametre birleştirilmiş veya exception içinden taşınmış dinamik mesaj gönderilmez.
- `businessErrorCode` servis bazlı numeric kod, `code` ise localization için stabil symbolic anahtardır.
- Numeric aralıkların güncel gruplandırma matrisi ve tam API kataloğu [01-error-codes.md](../../api-docs/01-error-codes.md) içindedir; enum'lar source of truth'tur.

## Response contract

```json
{
  "timestamp": "2026-09-06T10:30:00Z",
  "status": 409,
  "code": "PARTICIPANT_CONFLICT",
  "businessErrorCode": 411,
  "message": "Participant is already in this debate",
  "path": "/api/v1/debates/42/join"
}
```

- `message` her zaman error code'un statik mesajıdır.
- `title` ve `parameters` response'tan kaldırılmıştır.
- `validationErrors` yalnızca validation response'larında bulunur ve alan bazlı doğrulama ayrıntılarını taşır.
- Teknik ayrıntılar yalnızca İngilizce loglarda tutulur.
- Error response factory ve security writer aynı statik mesaj kuralını kullanır.

## Domain exception hiyerarşisi

Tüm domain exception'ları servis içindeki `BaseException` sınıfının doğrudan alt sınıfıdır; aşağıdaki domain sınıfları birbirlerinin alt sınıfı değildir.

### debate-service

```text
BaseException
├── DebateException
├── ParticipantException
├── ClubException
├── ArgumentException
├── ChatException
├── ReactionException
├── TagException
├── VoteException
├── VoiceException
└── ModerationException
```

### user-service

```text
BaseException
├── UserException
├── AuthenticationException
├── SocialException
├── ClubException
├── EmailException
├── ModerationException
└── LegalException
```

### file-service

```text
BaseException
├── FileException
└── ClubException
```

### notification-service

```text
BaseException
└── NotificationException
```

Her servis domain handler'ı `@Order(1)`, global validation/persistence/catch-all handler'ı `@Order` ile çalışır. Her hata kodu için ayrı exception sınıfı yerine domain exception'ları ve servis error enum'ları kullanılır.

## debate-service

| Base class | Code | HTTP | Statik mesaj |
|---|---|---:|---|
| `DebateException` | `DEBATE_NOT_FOUND` 400 | 404 | Debate not found |
| `DebateException` | `DEBATE_NOT_LIVE` 401 | 403 | Debate is not live |
| `DebateException` | `DEBATE_ACCESS_FORBIDDEN` 402 | 403 | You do not have access to this debate |
| `DebateException` | `DEBATE_STATE_INVALID` 403 | 400 | Invalid debate state for this operation |
| `DebateException` | `DEBATE_CAPACITY_REACHED` 404 | 409 | Debate has reached maximum participant capacity |
| `DebateException` | `CREATOR_PERMISSION_REQUIRED` 405 | 403 | Only the creator can perform this action |
| `DebateException` | `MANAGEMENT_PERMISSION_REQUIRED` 406 | 403 | Only creator or moderator can perform this action |
| `ParticipantException` | `PARTICIPATION_REQUIRED` 410 | 403 | You are not a participant of this debate |
| `ParticipantException` | `PARTICIPANT_CONFLICT` 411 | 409 | Participant is already in this debate |
| `ParticipantException` | `PARTICIPANT_KICKED` 412 | 403 | Kicked participants cannot rejoin this debate |
| `ParticipantException` | `PARTICIPANT_NOT_KICKED` 413 | 400 | Participant is not kicked |
| `ParticipantException` | `PARTICIPANT_STATE_INVALID` 414 | 409 | Invalid participant state for this operation |
| `ParticipantException` | `OBSERVER_ACTION_FORBIDDEN` 415 | 403 | Observers cannot perform this action |
| `ParticipantException` | `CREATOR_ROLE_PROTECTED` 416 | 409 | Cannot remove creator role |
| `ParticipantException` | `INVITATION_NOT_ALLOWED` 417 | 403 | User cannot be invited to this debate |
| `ClubException` | `CLUB_NOT_FOUND` 420 | 404 | Club not found |
| `ClubException` | `CLUB_ACCESS_FORBIDDEN` 421 | 403 | Club access denied |
| `ClubException` | `CLUB_SCOPE_INVALID` 422 | 400 | Invalid club debate scope |
| `ClubException` | `CLUB_ID_IMMUTABLE` 423 | 400 | Club id cannot be changed after debate creation |
| `ArgumentException` / `ChatException` | `CONTENT_OWNER_REQUIRED` 430 | 403 | You can only modify your own content |
| `ArgumentException` | `ARGUMENT_NOT_FOUND` 431 | 404 | Argument not found |
| `ChatException` | `MESSAGE_NOT_FOUND` 432 | 404 | Message not found |
| `ReactionException` | `REACTION_ALREADY_EXISTS` 433 | 400 | You have already reacted to this argument |
| `ReactionException` | `REACTION_NOT_FOUND` 434 | 404 | Reaction not found |
| `TagException` | `TAG_NOT_FOUND` 435 | 404 | Tag not found |
| `VoteException` | `OBSERVER_SIDE_REQUIRED` 440 | 403 | Only OBSERVER-side participants can vote |
| `VoteException` | `VOTING_NOT_OPEN` 441 | 403 | Voting is not open for this debate |
| `VoteException` | `VOTING_STATE_INVALID` 442 | 400 | Invalid voting state for this operation |
| `VoteException` | `SELF_VOTE_FORBIDDEN` 443 | 400 | Participants cannot vote for themselves |
| `VoteException` | `MVP_CANDIDATE_INELIGIBLE` 444 | 400 | MVP candidate must be an accepted participant |
| `VoiceException` | `VOICE_PROVIDER_UNAVAILABLE` 450 | 503 | Voice provider is unavailable |
| `VoiceException` | `VOICE_ACTION_FORBIDDEN` 451 | 403 | You are not allowed to perform this voice action |
| `ModerationException` | `MODERATION_TARGET_INVALID` 470 | 400 | Moderation target is invalid |
| `ModerationException` | `MODERATION_EVIDENCE_FAILED` 471 | 500 | Failed to create moderation evidence |
| Common | `VALIDATION_ERROR` 490 | 400 | Validation failed |
| Common | `RESOURCE_CONFLICT` 491 | 409 | Resource conflict |
| Common | `SERVER_ERROR` 492 | 500 | Unexpected server error |
| Common | `INVALID_PARAMETER` 493 | 400 | Request parameter is invalid |
| Common | `INVALID_REQUEST` 494 | 400 | Request is invalid |
| Common | `AUTHENTICATION_REQUIRED` 495 | 401 | Authentication is required |
| Common | `ACCESS_DENIED` 496 | 403 | Access to this resource is denied |

Kod blokları: `400–409` Debate, `410–419` Participant, `420–429` Club, `430–439` Content, `440–449` Vote, `450–459` Voice, `470–479` Moderation, `490–499` Common.

`CLUB_SYNC_UNAVAILABLE`, `INVALID_DEBATE_STATUS`, `ONLY_OBSERVER_CAN_VOTE`, `LIVEKIT_API_ERROR`, `DATA_INTEGRITY_ERROR` ve `INTERNAL_ERROR` kaldırılmış veya yeni code'larla değiştirilmiştir. Yerel Club projection'ı bulunamadığında `CLUB_NOT_FOUND` kullanılır.

## user-service

| Base class | Code | HTTP | Statik mesaj |
|---|---|---:|---|
| `AuthenticationException` | `BAD_CREDENTIALS` 300 | 401 | Login and / or Password is incorrect |
| `AuthenticationException` | `VERIFICATION_TOKEN_INVALID` 301 | 400 | Verification token is invalid |
| `AuthenticationException` | `ACCOUNT_ALREADY_ACTIVATED` 302 | 400 | Account is already activated |
| `AuthenticationException` | `PASSWORD_MISMATCH` 303 | 400 | Password confirmation does not match |
| `AuthenticationException` | `INCORRECT_PASSWORD` 304 | 400 | Current password is incorrect |
| `AuthenticationException` | `REFRESH_TOKEN_INVALID` 305 | 401 | Refresh token is invalid or expired |
| `AuthenticationException` | `ACCOUNT_DISABLED` 306 | 403 | Account is disabled |
| `AuthenticationException` | `ACCOUNT_LOCKED` 307 | 403 | Account is locked |
| `AuthenticationException` | `ACCOUNT_PENDING_ONBOARDING` 308 | 409 | OAuth onboarding is required |
| `AuthenticationException` | `ACCOUNT_PENDING_ACTIVATION` 309 | 403 | Account activation is required |
| `UserException` | `USER_NOT_FOUND` 310 | 404 | User not found |
| `UserException` | `USER_ALREADY_EXISTS` 311 | 409 | User already exists |
| `AuthenticationException` | `AUTH_METHOD_CONFLICT` 312 | 409 | An account already exists with another authentication method |
| `AuthenticationException` | `PROVIDER_EMAIL_UNVERIFIED` 313 | 401 | Provider email is not verified |
| `AuthenticationException` | `PROVIDER_EMAIL_REQUIRED` 314 | 400 | Provider email is required |
| `AuthenticationException` | `PROVIDER_TOKEN_INVALID` 315 | 401 | Provider identity token is invalid |
| `AuthenticationException` | `PASSWORD_AUTHENTICATION_REQUIRED` 316 | 403 | Password authentication is not configured for this account |
| `UserException` | `USER_ROLE_NOT_CONFIGURED` 317 | 500 | User role is not configured |
| `AuthenticationException` | `OAUTH_PROVIDER_CONFIGURATION_INVALID` 318 | 500 | OAuth provider configuration is invalid |
| `AuthenticationException` | `OAUTH_PROVIDER_KEYS_UNAVAILABLE` 319 | 502 | OAuth provider signing keys are unavailable |
| `SocialException` | `SOCIAL_SELF_INTERACTION` 320 | 400 | A user cannot follow or block themselves |
| `SocialException` | `SOCIAL_INTERACTION_BLOCKED` 321 | 403 | This social interaction is blocked |
| `ClubException` | `CLUB_NOT_FOUND` 330 | 404 | Club not found |
| `ClubException` | `CLUB_ACCESS_FORBIDDEN` 331 | 403 | Club access denied |
| `ClubException` | `MEMBERSHIP_NOT_FOUND` 332 | 404 | Club membership not found |
| `ClubException` | `MEMBERSHIP_CONFLICT` 333 | 409 | Club membership operation is not allowed |
| `EmailException` | `EMAIL_SEND_FAILED` 340 | 500 | Failed to send email |
| `UserException` | `OUTBOX_PAYLOAD_SERIALIZATION_FAILED` 341 | 500 | Failed to create event payload |
| `ModerationException` | `MODERATION_REPORT_NOT_FOUND` 350 | 404 | Moderation report not found |
| `ModerationException` | `MODERATION_ACTION_INVALID` 351 | 400 | Moderation action is invalid |
| `ModerationException` | `MODERATION_REPORT_STATE_INVALID` 352 | 400 | Moderation report state is invalid |
| `ModerationException` | `MODERATION_EVIDENCE_FAILED` 353 | 500 | Failed to create moderation evidence |
| `ModerationException` | `MODERATION_TARGET_INVALID` 354 | 400 | Moderation target is invalid |
| `AuthenticationException` | `OAUTH_DELETION_PROOF_REQUIRED` 355 | 400 | Fresh OAuth deletion proof is required |
| `AuthenticationException` | `OAUTH_DELETION_IDENTITY_MISMATCH` 356 | 403 | OAuth deletion proof does not belong to the current account |
| `AuthenticationException` | `OAUTH_PROVIDER_UNAVAILABLE` 357 | 502 | OAuth provider is temporarily unavailable |
| `LegalException` | `AGE_REQUIREMENT_NOT_MET` 360 | 403 | Account does not meet the minimum age requirement |
| `LegalException` | `LEGAL_DOCUMENTS_UNAVAILABLE` 361 | 503 | Current legal documents are not configured |
| `LegalException` | `LEGAL_DOCUMENT_VERSION_MISMATCH` 362 | 409 | Legal document version or locale is out of date |
| `LegalException` | `LEGAL_ACCEPTANCE_REQUIRED` 363 | 428 | Required legal documents have not been accepted |
| Common | `VALIDATION_ERROR` 390 | 400 | Validation failed |
| Common | `RESOURCE_CONFLICT` 391 | 409 | Resource conflict |
| Common | `SERVER_ERROR` 392 | 500 | Unexpected server error |
| Common | `INVALID_PARAMETER` 393 | 400 | Request parameter is invalid |
| Common | `INVALID_REQUEST` 394 | 400 | Request is invalid |
| Common | `AUTHENTICATION_REQUIRED` 395 | 401 | Authentication is required |
| Common | `ACCESS_DENIED` 396 | 403 | Access to this resource is denied |

Kod blokları: `300–309` Authentication/account state, `310–319` User ve OAuth identity, `320–329` Social, `330–339` Club/membership, `340–349` Email/outbox, `350–354` Moderation, `355–359` OAuth deletion/provider, `360–369` yaş/legal acceptance, `390–399` Common. `ACTIVATION_TOKEN_INVALID` yerine ortak `VERIFICATION_TOKEN_INVALID` kullanılır. `358–359` şu an ayrılmıştır.

## file-service

| Base class | Code | HTTP | Statik mesaj |
|---|---|---:|---|
| `FileException` | `FILE_NOT_FOUND` 500 | 404 | File not found |
| `FileException` | `FILE_TOO_LARGE` 501 | 413 | File exceeds maximum allowed size |
| `FileException` | `UNSUPPORTED_FILE_TYPE` 502 | 415 | File type is not supported |
| `FileException` | `FILE_ACCESS_FORBIDDEN` 503 | 403 | You do not have permission to access this file |
| `FileException` | `FILE_STATE_INVALID` 504 | 400 | File is not in a confirmable state |
| `ClubException` | `CLUB_ACCESS_FORBIDDEN` 510 | 403 | Club access denied |
| Common | `VALIDATION_ERROR` 590 | 400 | Validation failed |
| Common | `RESOURCE_CONFLICT` 591 | 409 | Resource conflict |
| Common | `SERVER_ERROR` 592 | 500 | Unexpected server error |
| Common | `INVALID_PARAMETER` 593 | 400 | Request parameter is invalid |
| Common | `INVALID_REQUEST` 594 | 400 | Request is invalid |
| Common | `AUTHENTICATION_REQUIRED` 595 | 401 | Authentication is required |
| Common | `ACCESS_DENIED` 596 | 403 | Access to this resource is denied |

Kod blokları: `500–509` File, `510–519` Club, `570–579` Moderation, `590–599` Common. Moderation media cleanup trusted event ile idempotent yürüdüğü için şu an file-service'e özel moderation business code üretilmez. File projection'ı source of truth olmadığı için ayrıca `CLUB_NOT_FOUND` kullanılmaz.

## notification-service

| Base class | Code | HTTP | Statik mesaj |
|---|---|---:|---|
| `NotificationException` | `NOTIFICATION_NOT_FOUND` 600 | 404 | Notification not found |
| Common | `VALIDATION_ERROR` 690 | 400 | Validation failed |
| Common | `RESOURCE_CONFLICT` 691 | 409 | Resource conflict |
| Common | `SERVER_ERROR` 692 | 500 | Unexpected server error |
| Common | `INVALID_PARAMETER` 693 | 400 | Request parameter is invalid |
| Common | `INVALID_REQUEST` 694 | 400 | Request is invalid |
| Common | `AUTHENTICATION_REQUIRED` 695 | 401 | Authentication is required |
| Common | `ACCESS_DENIED` 696 | 403 | Access to this resource is denied |

Kod blokları: `600–609` Notification, `670–679` Moderation, `690–699` Common. Moderation consumer'ı domain exception üretmediği için bu aralık şu an kullanılmaz. Notification limit ve cursor hataları `INVALID_REQUEST` ile eşlenir.

## Ortak statik mesaj sözleşmesi

Numeric code servis bazında değişebilir; aşağıdaki symbolic code'ların mesajları birebir aynıdır:

| Code | Statik mesaj |
|---|---|
| `VALIDATION_ERROR` | Validation failed |
| `RESOURCE_CONFLICT` | Resource conflict |
| `SERVER_ERROR` | Unexpected server error |
| `INVALID_PARAMETER` | Request parameter is invalid |
| `INVALID_REQUEST` | Request is invalid |
| `AUTHENTICATION_REQUIRED` | Authentication is required |
| `ACCESS_DENIED` | Access to this resource is denied |

## api-gateway

| Code | HTTP | Statik mesaj |
|---|---:|---|
| `AUTHENTICATION_REQUIRED` 700 | 401 | Authentication is required |
| `INVALID_TOKEN` 701 | 401 | Access token is invalid or expired |
| `RATE_LIMIT_EXCEEDED` 710 | 429 | Too many requests |

## Uygulama kontrol listesi

- [x] Domain base exception'ları ve `@Order(1)` handler'lar oluşturuldu.
- [x] Leaf exception sınıfları kaldırıldı.
- [x] Error code numeric blokları servis ve domain sınırlarına ayrıldı.
- [x] `message` alanı statik catalog mesajına bağlandı.
- [x] `title` ve parametre taşıyan response alanları kaldırıldı.
- [x] Security response writer'ları ve gateway filtreleri yeni sözleşmeye uyarlandı.
- [x] `CLUB_SYNC_UNAVAILABLE` yerine `CLUB_NOT_FOUND` davranışı uygulandı.
- [x] Vote-side, participant-state, voting-state ve voice-action code'ları ayrıştırıldı.
- [x] Unit testler yeni exception hiyerarşisi ve static mesaj sözleşmesine uyarlandı.
- [x] Eski code adlarının production exception mapping'lerinde kullanılmadığı doğrulandı.
