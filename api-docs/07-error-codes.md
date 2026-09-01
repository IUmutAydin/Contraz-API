# Hata Kodları

Business error kodları servis bazında ayrılmıştır. Kod aralıkları servisler arasında çakışmaz ve her servis kendi aralığında ardışık değerler kullanır.

Aynı business anlamı taşıyan hatalarda servisler aynı HTTP status ve stable enum anlamını korur; sayısal code servis aralığına aittir ve servisler arasında aynı olmak zorunda değildir. Client code'u servis bağlamıyla birlikte değerlendirmelidir.

## Kod aralıkları

| Aralık | Servis |
|--------|--------|
| 300–319 | user-service |
| 400–430 | debate-service |
| 500–508 | file-service |
| 600–604 | notification-service |
| 700 | api-gateway |

## Response formatları

### user-service ve debate-service

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hata zamanı |
| `businessErrorCode` | Integer | Servis business hata kodu |
| `businessErrorDescription` | String | Kodun sabit açıklaması |
| `error` | String | İşlem veya hata mesajı |
| `validationErrors` | Set<String> | Bean Validation hataları |
| `errors` | Map<String,String> | Alan bazlı hatalar |

### file-service

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hata zamanı |
| `status` | int | HTTP status kodu |
| `error` | String | HTTP hata adı |
| `code` | String | Business hata kodunun sayısal değeri |
| `message` | String | Hata mesajı |
| `path` | String | İstek yolu |

### notification-service

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hata zamanı |
| `businessErrorCode` | Integer | Servis business hata kodu |
| `businessErrorDescription` | String | Kodun sabit açıklaması |
| `error` | String | Hata adı |
| `description` | String | Hata mesajı |
| `validationErrors` | Set<String> | Validation hataları |

### api-gateway

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hata zamanı |
| `businessErrorCode` | Integer | Gateway business hata kodu |
| `businessErrorDescription` | String | Kodun sabit açıklaması |
| `error` | String | Kullanıcıya dönen hata mesajı |

## Örnekler

### debate-service

```json
{
  "timestamp": "2026-06-13T10:15:30Z",
  "businessErrorCode": 415,
  "businessErrorDescription": "Only observers can vote",
  "error": "Only observers can vote"
}
```

### file-service

```json
{
  "timestamp": "2026-06-13T10:15:30Z",
  "status": 404,
  "error": "Not Found",
  "code": "500",
  "message": "File not found with id: 99",
  "path": "/files/profile-pictures/99"
}
```

### api-gateway — HTTP 429

Rate limit aşıldığında response HTTP 429, `Retry-After` başlığı ve aşağıdaki body ile döner:

```json
{
  "timestamp": "2026-06-13T10:15:30Z",
  "businessErrorCode": 700,
  "businessErrorDescription": "Too many requests",
  "error": "Too many requests"
}
```

429 gateway'de `RateLimiterFilter` tarafından üretilir. Route'a göre Redis fixed-window counter uygulanır; limit aşımında backend servislerine istek iletilmez.

## user-service (300–319)

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 300 | 401 | BAD_CREDENTIALS | Login and / or Password is incorrect |
| 301 | 400 | ACTIVATION_TOKEN_INVALID | Activation token is invalid |
| 302 | 404 | USER_NOT_FOUND | User not found |
| 303 | 409 | USER_ALREADY_EXISTS | User already exists |
| 304 | 400 | ACCOUNT_ALREADY_ACTIVATED | Account is already activated |
| 305 | 400 | PASSWORD_MISMATCH | Password confirmation does not match |
| 306 | 400 | INCORRECT_PASSWORD | Current password is incorrect |
| 307 | 401 | REFRESH_TOKEN_INVALID | Refresh token is invalid or expired |
| 308 | 403 | ACCOUNT_DISABLED | Account is disabled |
| 309 | 403 | ACCOUNT_LOCKED | Account is locked |
| 310 | 400 | SELF_SOCIAL_INTERACTION | A user cannot follow or block themselves |
| 311 | 403 | BLOCKED_USER_INTERACTION | This social interaction is blocked |
| 312 | 404 | CLUB_NOT_FOUND | Club not found |
| 313 | 403 | CLUB_ACCESS_DENIED | Club access denied |
| 314 | 404 | CLUB_MEMBERSHIP_NOT_FOUND | Club membership not found |
| 315 | 409 | CLUB_MEMBERSHIP_CONFLICT | Club membership operation is not allowed |
| 316 | 500 | EMAIL_SEND_FAILED | Failed to send email |
| 317 | 400 | VALIDATION_ERROR | Validation error |
| 318 | 409 | DATA_INTEGRITY_ERROR | Data integrity violation |
| 319 | 500 | INTERNAL_ERROR | An unexpected error occurred |

## debate-service (400–430, 432–433)

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 400 | 404 | DEBATE_NOT_FOUND | Debate not found |
| 401 | 403 | DEBATE_NOT_LIVE | Debate is not live |
| 402 | 403 | DEBATE_ACCESS_DENIED | You do not have access to this debate |
| 403 | 403 | NOT_PARTICIPANT | You are not a participant of this debate |
| 404 | 403 | OBSERVER_NOT_ALLOWED | Observers cannot perform this action |
| 405 | 403 | NOT_OWNER | You can only modify your own content |
| 406 | 404 | ARGUMENT_NOT_FOUND | Argument not found |
| 407 | 404 | MESSAGE_NOT_FOUND | Message not found |
| 408 | 400 | JOIN_REQUEST_ALREADY_PENDING | You already have a pending join request |
| 409 | 403 | NOT_CREATOR_OR_MODERATOR | Only creator or moderator can perform this action |
| 410 | 400 | CANNOT_REMOVE_CREATOR_ROLE | Cannot remove creator role |
| 411 | 400 | INVALID_DEBATE_STATUS | Invalid debate status for this operation |
| 412 | 403 | NOT_CREATOR | Only the creator can perform this action |
| 413 | 400 | DEBATE_FULL | Debate has reached maximum participant capacity |
| 414 | 404 | TAG_NOT_FOUND | Tag not found |
| 415 | 403 | ONLY_OBSERVER_CAN_VOTE | Only observers can vote |
| 416 | 400 | DUPLICATE_REACTION | You have already reacted to this argument |
| 417 | 404 | REACTION_NOT_FOUND | Reaction not found |
| 418 | 403 | VOTING_NOT_OPEN | Voting is not open for this debate |
| 419 | 503 | LIVEKIT_API_ERROR | LiveKit API call failed |
| 420 | 400 | PARTICIPANT_NOT_KICKED | Participant is not kicked |
| 421 | 403 | KICKED_PARTICIPANT | Kicked participants cannot rejoin this debate |
| 422 | 403 | USER_CANNOT_BE_INVITED | User cannot be invited to this debate |
| 423 | 404 | CLUB_NOT_FOUND | Club not found |
| 424 | 403 | CLUB_ACCESS_DENIED | Club access denied |
| 425 | 400 | INVALID_CLUB_SCOPE | Invalid club debate scope |
| 426 | 400 | CLUB_ID_IMMUTABLE | Club id cannot be changed after debate creation |
| 427 | 503 | CLUB_NOT_SYNCHRONIZED | Club is not synchronized yet |
| 428 | 409 | DATA_INTEGRITY_ERROR | Data integrity violation |
| 429 | 400 | VALIDATION_ERROR | Validation error |
| 430 | 500 | INTERNAL_ERROR | An unexpected error occurred |
| 432 | 400 | MVP_CANDIDATE_NOT_ELIGIBLE | MVP candidate must be an accepted participant |
| 433 | 400 | SELF_VOTE_NOT_ALLOWED | Participants cannot vote for themselves |

## file-service (500–508)

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 500 | 404 | FILE_NOT_FOUND | File not found |
| 501 | 413 | FILE_TOO_LARGE | File exceeds maximum allowed size |
| 502 | 415 | UNSUPPORTED_FILE_TYPE | File type is not supported |
| 503 | 403 | FILE_ACCESS_DENIED | You do not have permission to access this file |
| 504 | 403 | CLUB_ACCESS_DENIED | Club access denied |
| 505 | 400 | FILE_STATE_INVALID | File is not in a confirmable state |
| 506 | 400 | VALIDATION_ERROR | Validation error |
| 507 | 409 | DATA_INTEGRITY_ERROR | Data integrity violation |
| 508 | 500 | INTERNAL_ERROR | An unexpected error occurred |

## notification-service (600–604)

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 600 | 404 | NOTIFICATION_NOT_FOUND | Notification not found |
| 601 | 400 | INVALID_REQUEST | Notification request is invalid |
| 602 | 400 | VALIDATION_ERROR | Validation error |
| 603 | 409 | DATA_INTEGRITY_ERROR | Data integrity violation |
| 604 | 500 | INTERNAL_ERROR | An unexpected error occurred |

## api-gateway (700)

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 700 | 429 | RATE_LIMIT_EXCEEDED | Too many requests |
