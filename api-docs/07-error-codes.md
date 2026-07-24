# Hata Kodları

> Bu tablo kod tabanındaki `BusinessErrorCodes.java` enum'larından üretilmiştir.

## ExceptionResponse Formatı

**debate-service** ve **user-service** aynı formatı döner:

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hata zamanı |
| `businessErrorCode` | Integer | Business kod (aşağıdaki tablolar) |
| `businessErrorDescription` | String | Kod açıklaması |
| `error` | String | HTTP hata mesajı |
| `validationErrors` | Set\<String\> | Bean Validation hataları |
| `errors` | Map\<String,String\> | Alan bazlı hatalar |

**file-service** farklı bir record formatı kullanır:

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hata zamanı |
| `status` | int | HTTP status kodu |
| `error` | String | HTTP hata mesajı |
| `code` | String | Business enum adı |
| `message` | String | Açıklama |
| `path` | String | İstek yolu |

### Örnek — debate/user-service

```json
{
  "timestamp": "2026-06-13T10:15:30Z",
  "businessErrorCode": 415,
  "businessErrorDescription": "Only observers can vote",
  "error": "Forbidden"
}
```

### Örnek — file-service

```json
{
  "timestamp": "2026-06-13T10:15:30Z",
  "status": 404,
  "error": "Not Found",
  "code": "FILE_NOT_FOUND",
  "message": "File not found",
  "path": "/files/profile-pictures/99"
}
```

## Code Range

| Range | Servis |
|-------|--------|
| 300 serisi | user-service |
| 400 serisi | debate-service |
| 500 serisi | file-service |

## debate-service (400–420)

| Code | HTTP Status | Enum Adı | Açıklama |
|------|-------------|----------|----------|
| 400 | 404 NOT_FOUND | DEBATE_NOT_FOUND | Debate not found |
| 401 | 403 FORBIDDEN | DEBATE_NOT_LIVE | Debate is not live |
| 402 | 403 FORBIDDEN | DEBATE_ACCESS_DENIED | You do not have access to this debate |
| 403 | 403 FORBIDDEN | NOT_PARTICIPANT | You are not a participant of this debate |
| 404 | 403 FORBIDDEN | OBSERVER_NOT_ALLOWED | Observers cannot perform this action |
| 405 | 403 FORBIDDEN | NOT_OWNER | You can only modify your own content |
| 406 | 404 NOT_FOUND | ARGUMENT_NOT_FOUND | Argument not found |
| 407 | 404 NOT_FOUND | MESSAGE_NOT_FOUND | Message not found |
| 408 | 400 BAD_REQUEST | JOIN_REQUEST_ALREADY_PENDING | You already have a pending join request |
| 409 | 403 FORBIDDEN | NOT_CREATOR_OR_MODERATOR | Only creator or moderator can perform this action |
| 410 | 400 BAD_REQUEST | CANNOT_REMOVE_CREATOR_ROLE | Cannot remove creator role |
| 411 | 400 BAD_REQUEST | INVALID_DEBATE_STATUS | Invalid debate status for this operation |
| 412 | 403 FORBIDDEN | NOT_CREATOR | Only the creator can perform this action |
| 413 | 400 BAD_REQUEST | DEBATE_FULL | Debate has reached maximum participant capacity |
| 414 | 404 NOT_FOUND | TAG_NOT_FOUND | Tag not found |
| 415 | 403 FORBIDDEN | ONLY_OBSERVER_CAN_VOTE | Only observers can vote |
| 416 | 400 BAD_REQUEST | DUPLICATE_REACTION | You have already reacted to this argument |
| 417 | 404 NOT_FOUND | REACTION_NOT_FOUND | Reaction not found |
| 418 | 403 FORBIDDEN | VOTING_NOT_OPEN | Voting is not open for this debate |
| 419 | 503 SERVICE_UNAVAILABLE | LIVEKIT_API_ERROR | LiveKit API call failed |
| 420 | 503 SERVICE_UNAVAILABLE | VOICE_NOT_AVAILABLE | Voice chat is not available for this debate |

## user-service (304–315)

| Code | HTTP Status | Enum Adı | Açıklama |
|------|-------------|----------|----------|
| 304 | 401 UNAUTHORIZED | BAD_CREDENTIALS | Login and / or Password is incorrect |
| 305 | 400 BAD_REQUEST | ACTIVATION_TOKEN_INVALID | Activation token is invalid |
| 307 | 404 NOT_FOUND | USER_NOT_FOUND | User not found |
| 309 | 409 CONFLICT | USER_ALREADY_EXISTS | User already exists |
| 310 | 400 BAD_REQUEST | ACCOUNT_ALREADY_ACTIVATED | Account is already activated |
| 311 | 400 BAD_REQUEST | PASSWORD_MISMATCH | Password confirmation does not match |
| 312 | 400 BAD_REQUEST | INCORRECT_PASSWORD | Current password is incorrect |
| 313 | 401 UNAUTHORIZED | REFRESH_TOKEN_INVALID | Refresh token is invalid or expired |
| 314 | 403 FORBIDDEN | ACCOUNT_DISABLED | Account is disabled |
| 315 | 403 FORBIDDEN | ACCOUNT_LOCKED | Account is locked |

## file-service (500–599)

| Code | HTTP Status | Enum Adı | Açıklama |
|------|-------------|----------|----------|
| 500 | 404 NOT_FOUND | FILE_NOT_FOUND | File not found |
| 501 | 413 CONTENT_TOO_LARGE | FILE_TOO_LARGE | File exceeds maximum allowed size |
| 502 | 415 UNSUPPORTED_MEDIA_TYPE | UNSUPPORTED_FILE_TYPE | File type is not supported |
| 504 | 403 FORBIDDEN | FILE_OWNERSHIP_ERROR | You do not have permission to access this file |
| 510 | 400 BAD_REQUEST | VALIDATION_ERROR | Validation error |
| 599 | 500 INTERNAL_SERVER_ERROR | INTERNAL_ERROR | An unexpected error occurred |
