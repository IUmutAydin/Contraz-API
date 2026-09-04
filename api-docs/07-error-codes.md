# Hata Kodları

## Ortak response sözleşmesi

Tüm HTTP servisleri ve API gateway aynı hata response gövdesini kullanır. `businessErrorCode` geriye dönük sayısal uyumluluk alanıdır; yeni istemciler makine tarafından işlenecek stabil `code` alanını kullanmalıdır.

| Alan | Tip | Açıklama |
|------|-----|----------|
| `timestamp` | Instant | Hatanın üretildiği zaman |
| `status` | int | HTTP status kodu |
| `code` | String | Stabil business hata kodu; enum adı |
| `businessErrorCode` | Integer | Servis içi sayısal uyumluluk kodu |
| `title` | String | Kodun güvenli ve sabit açıklaması |
| `message` | String | İstek bağlamındaki güvenli açıklama |
| `path` | String | İstek yolu |
| `validationErrors` | Map<String,List<String>> | Alan bazlı doğrulama hataları |

Boş alanlar JSON’a yazılmaz. `validationErrors` yalnızca doğrulama hatalarında doldurulur.

Response body üretimi MVC servislerinde `ErrorResponseFactory`, Security callback response yazımı ise `ErrorResponseWriter` üzerinden yapılır. API gateway’in reactive filtreleri de aynı sorumluluk ayrımıyla gateway’e ait factory ve writer’ı kullanır.

İç exception ayrıntıları loglanır; beklenmeyen hatalarda istemciye yalnızca güvenli genel mesaj döner. Domain hatalarında `message`, domain’in kullanıcıya gösterilebilir açıklamasıdır.

## Kodların yorumu

Sayısal kodlar servisler arasında global olarak unique değildir. Aynı iş anlamı farklı servislerde aynı enum adı, HTTP status ve açıklama ile korunur; servis bazlı kod aralıkları mevcut client uyumluluğu nedeniyle farklı olabilir.

| Servis | Kod aralığı |
|--------|-------------|
| api-gateway | 700–702 |
| user-service | 300–323 |
| debate-service | 400–430, 432–435, 490–491 |
| file-service | 500–512 |
| notification-service | 600–607 |

## Downstream security kodları

| Servis | Authentication required | Authorization / token error |
|--------|-------------------------|--------------|
| debate-service | 434 / 401 | 435 / 403 |
| file-service | 511 / 401 | 512 / 403 |
| notification-service | 605 / 401 | 606 / 403 |
| user-service | 320 / 401 | 321 / 403 |
| api-gateway | 700 / 401 | Invalid token: 701 / 401 |

## user-service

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
| 320 | 401 | AUTHENTICATION_REQUIRED | Authentication is required |
| 321 | 403 | ACCESS_DENIED | Access to this resource is denied |
| 322 | 400 | INVALID_PARAMETER | Request parameter is invalid |
| 323 | 400 | INVALID_REQUEST | Request is invalid |

## debate-service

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
| 434 | 401 | AUTHENTICATION_REQUIRED | Authentication is required |
| 435 | 403 | ACCESS_DENIED | Access to this resource is denied |
| 490 | 400 | INVALID_PARAMETER | Request parameter is invalid |
| 491 | 400 | INVALID_REQUEST | Request is invalid |

## file-service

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
| 509 | 400 | INVALID_PARAMETER | Request parameter is invalid |
| 510 | 400 | INVALID_REQUEST | Request is invalid |
| 511 | 401 | AUTHENTICATION_REQUIRED | Authentication is required |
| 512 | 403 | ACCESS_DENIED | Access to this resource is denied |

## notification-service

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 600 | 404 | NOTIFICATION_NOT_FOUND | Notification not found |
| 601 | 400 | INVALID_REQUEST | Request is invalid |
| 602 | 400 | VALIDATION_ERROR | Validation error |
| 603 | 409 | DATA_INTEGRITY_ERROR | Data integrity violation |
| 604 | 500 | INTERNAL_ERROR | An unexpected error occurred |
| 605 | 401 | AUTHENTICATION_REQUIRED | Authentication is required |
| 606 | 403 | ACCESS_DENIED | Access to this resource is denied |
| 607 | 400 | INVALID_PARAMETER | Request parameter is invalid |

## api-gateway

| Code | HTTP | Enum adı | Açıklama |
|------|------|----------|----------|
| 700 | 401 | AUTHENTICATION_REQUIRED | Authentication is required |
| 701 | 401 | INVALID_TOKEN | Access token is invalid or expired |
| 702 | 429 | RATE_LIMIT_EXCEEDED | Too many requests |

## Örnek — business hata

```json
{
  "timestamp": "2026-09-03T10:15:30Z",
  "status": 403,
  "code": "ONLY_OBSERVER_CAN_VOTE",
  "businessErrorCode": 415,
  "title": "Only observers can vote",
  "message": "Only observers can vote",
  "path": "/api/v1/debates/42/vote"
}
```

## Örnek — validation hatası

```json
{
  "timestamp": "2026-09-03T10:15:30Z",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "businessErrorCode": 317,
  "title": "Validation error",
  "message": "Validation error",
  "path": "/api/v1/auth/register",
  "validationErrors": {
    "email": ["must be a well-formed email address"]
  }
}
```

## Örnek — gateway rate limit

Rate limit aşıldığında gateway HTTP 429 ve `Retry-After` başlığı döner. Backend servisine istek iletilmez.

```json
{
  "timestamp": "2026-09-03T10:15:30Z",
  "status": 429,
  "code": "RATE_LIMIT_EXCEEDED",
  "businessErrorCode": 702,
  "title": "Too many requests",
  "message": "Too many requests",
  "path": "/api/v1/debates"
}
```
