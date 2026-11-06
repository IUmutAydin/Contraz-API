# Hata Kodları

## Ortak response sözleşmesi

`user-service`, `debate-service`, `file-service`, `notification-service` ve API gateway kendi numeric code aralıklarıyla aynı response şeklini kullanır. `code` localization için stabil symbolic anahtar, `businessErrorCode` ise servis bazlı numeric koddur. `config-server` ve `eureka-server` şu an bu business error catalog'una dahil değildir.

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

| Alan | Tip | Açıklama |
|---|---|---|
| `timestamp` | Instant | Hatanın üretildiği zaman |
| `status` | int | HTTP status kodu |
| `code` | String | Stabil business hata kodu; enum adı |
| `businessErrorCode` | Integer | Servis içi sayısal kod |
| `message` | String | Error code'dan gelen statik mesaj |
| `path` | String | İstek yolu |
| `validationErrors` | Map<String,List<String>> | Yalnız validation response'larında alan bazlı hatalar |

`title` ve `parameters` alanları yoktur. Domain exception mesajı response'a doğrudan aktarılmaz; factory her zaman error code catalog'undaki statik mesajı kullanır. Teknik ayrıntılar yalnızca loglanır.

## Client hata işleme sırası

1. HTTP status'u ve JSON response body'yi birlikte okuyun. Başarısız HTTP çağrılarında `code` ile feature'a özgü client davranışını seçin; `message` sabit İngilizce metindir ve lokalize kullanıcı metni olarak kullanılmamalıdır.
2. `code` symbolic adı servisler arasında aynı hata anlamını taşır. `businessErrorCode` yalnızca ilgili servis kataloğunda benzersizdir; tek başına global anahtar olarak saklamayın. Log veya destek ekranında servis adı, `code`, numeric değer, HTTP status ve `path` birlikte yararlıdır.
3. `validationErrors` varsa alan anahtarlarını form alanlarına eşleyin; kullanıcıya `message` metnini ham olarak göstermek yerine uygulamanın yerelleştirilmiş mesajını üretin.
4. Kimlik doğrulama hatasında yalnızca access token'ın geçersiz/sona ermiş olması olasıysa bir kez refresh deneyin. Refresh başarısızsa yerel oturumu temizleyip login isteyin. `BAD_CREDENTIALS`, provider token hatası veya yetki reddi için refresh döngüsü başlatmayın.
5. `409` conflict veya `428` precondition hatasında güncel kaynağı/koşulu yeniden okuyup kullanıcıdan gereken eylemi alın. Örneğin legal `362` yeni belge listesini alıp yeniden açık kabul ister; `363` eksik kabulü ister.
6. `403` yetki/hesap/yaş kararını bildirir; aynı isteği otomatik tekrarlamayın. `429` geldiğinde isteği durdurup client'ın kontrollü bekleme/yeniden deneme davranışını uygulayın. `5xx` için genel hizmet hatası gösterin; güvenli olduğu açık olmayan yazma isteklerini otomatik tekrarlamayın.

Hata gövdesi olmayan bağlantı kesintisi veya Gateway dışı proxy hataları bu katalogda olmayabilir. Client bu durumda HTTP/network katmanına göre genel hata ele almalıdır; hata mesajının her zaman `ExceptionResponse` JSON'u olacağını varsaymamalıdır.

## Swagger/OpenAPI yayını

Her downstream servis kendi `BusinessErrorCodes` enum'unu OpenAPI Components altında otomatik yayınlar. Swagger UI'da her servis için şu schema'lar bulunur:

| Schema | İçerik |
|---|---|
| `BusinessErrorCode` | `code` alanında dönen symbolic code enum'u |
| `BusinessErrorNumericCode` | `businessErrorCode` alanında dönen numeric code enum'u |
| `BusinessErrorCodeEntry` | Code, numeric code, HTTP status ve statik mesaj eşleşmesi |
| `BusinessErrorCodeCatalog` | Servisin tüm code/message kayıtlarının örnek kataloğu |

`ExceptionResponse.code` ve `ExceptionResponse.businessErrorCode` bu schema'lara referans verir. Tüm endpoint'lerdeki ortak `default` response `BusinessError` response component'ına bağlanır; endpoint'lere bütün hata kodları tekrar tekrar yazılmaz. Swagger kataloğunun source of truth'u ilgili servisin `BusinessErrorCodes` enum'udur; bu dosya insan tarafından okunabilir sözleşme kopyasıdır.

## Ortak code mesajları

Numeric değerler servisler arasında farklı olabilir; ortak symbolic code mesajları birebir aynıdır.

| Code | Mesaj |
|---|---|
| `VALIDATION_ERROR` | Validation failed |
| `RESOURCE_CONFLICT` | Resource conflict |
| `SERVER_ERROR` | Unexpected server error |
| `INVALID_PARAMETER` | Request parameter is invalid |
| `INVALID_REQUEST` | Request is invalid |
| `AUTHENTICATION_REQUIRED` | Authentication is required |
| `ACCESS_DENIED` | Access to this resource is denied |

## Gruplandırma matrisi

Numeric kod aralıkları servis ve domain bazında ayrılır. Atanmış numeric değerler client sözleşmesidir; yeni kod eklerken mevcut değerler yeniden numaralandırılmaz.

| Grup | user-service | debate-service | file-service | notification-service | api-gateway |
|---|---:|---:|---:|---:|---:|
| Authentication, account ve OAuth identity | `300–319` | — | — | — | `700–709` |
| Social | `320–329` | — | — | — | — |
| Club ve membership | `330–339` | `420–429` | `510–519` | — | — |
| Email ve outbox | `340–349` | — | — | — | — |
| Moderation | `350–354` | `470–479` | `570–579` ayrılmış | `670–679` ayrılmış | — |
| OAuth deletion/provider | `355–359` | — | — | — | — |
| Yaş ve legal acceptance | `360–369` | — | — | — | — |
| Debate | — | `400–409` | — | — | — |
| Participant | — | `410–419` | — | — | — |
| Content, chat ve reaction | — | `430–439` | — | — | — |
| Vote | — | `440–449` | — | — | — |
| Voice | — | `450–459` | — | — | — |
| File | — | — | `500–509` | — | — |
| Notification | — | — | — | `600–609` | — |
| Rate limit | — | — | — | — | `710–719` |
| Common response errors | `390–399` | `490–499` | `590–599` | `690–699` | Ayrı common bloğu yok |

`570–579` ve `670–679` aralıklarında şu an enum kodu tanımlı değildir. `config-server` ve `eureka-server` için de uygulama business error catalog'u bulunmaz; bu servisler bu API kataloğunun dışında tutulur.

## Exception hiyerarşisi ve handler eşlemesi

Her servis aynı iki katmanlı exception yapısını kullanır: `exception/handler/` altında ortak altyapı (`BusinessErrorCodes`, `ExceptionResponse`, `ErrorResponseFactory`, `ErrorResponseWriter`, `DomainExceptionHandler`, `GlobalExceptionHandler`), `exception/error/` altında domain başına ayrı pakette sınıflar (debate-service'te `argument/chat/club/debate/moderation/participant/reaction/tag/voice/vote`; user-service'te `authentication/club/email/legal/moderation/oauth/social/user`) — hepsi ortak `BaseException` sınıfından türer. Domain exception, kendi `BusinessErrorCodes` değerini tek alanda taşır; response `message`'ı her zaman enum'daki statik metindir.

Eşleme kuralı: `@Order(1)` ile işaretli `DomainExceptionHandler` yalnız `BaseException` sınıfını yakalar ve exception'ın `BusinessErrorCodes` değerini business code'a map eder; `@Order` (sıra verilmemiş) `GlobalExceptionHandler` ise yakalanmamış generic/validation hatalarını (`VALIDATION_ERROR`, `SERVER_ERROR`, `ACCESS_DENIED` vb.) aynı `ExceptionResponse` zarfıyla döndürür. Yeni bir hata eklerken domain paketinde exception sınıfı + enum kodu eklenir; atanmış numeric değerler client sözleşmesi olduğu için yeniden numaralandırılmaz, boşlukta yeni kod kullanılır.

## user-service

Kod blokları: `300–309` Authentication/account state, `310–319` User ve OAuth identity, `320–329` Social, `330–339` Club/membership, `340–349` Email/outbox, `350–354` Moderation, `355–359` OAuth deletion/provider, `360–369` Yaş ve legal acceptance, `390–399` Common.

| Code | HTTP | Enum adı | Mesaj |
|---:|---:|---|---|
| 300 | 401 | `BAD_CREDENTIALS` | Login and / or Password is incorrect |
| 301 | 400 | `VERIFICATION_TOKEN_INVALID` | Verification token is invalid |
| 302 | 400 | `ACCOUNT_ALREADY_ACTIVATED` | Account is already activated |
| 303 | 400 | `PASSWORD_MISMATCH` | Password confirmation does not match |
| 304 | 400 | `INCORRECT_PASSWORD` | Current password is incorrect |
| 305 | 401 | `REFRESH_TOKEN_INVALID` | Refresh token is invalid or expired |
| 306 | 403 | `ACCOUNT_DISABLED` | Account is disabled |
| 307 | 403 | `ACCOUNT_LOCKED` | Account is locked |
| 308 | 409 | `ACCOUNT_PENDING_ONBOARDING` | OAuth onboarding is required |
| 309 | 403 | `ACCOUNT_PENDING_ACTIVATION` | Account activation is required |
| 310 | 404 | `USER_NOT_FOUND` | User not found |
| 311 | 409 | `USER_ALREADY_EXISTS` | User already exists |
| 312 | 409 | `AUTH_METHOD_CONFLICT` | This email is already registered. Use your existing sign-in method, or contact support to restore access. |
| 313 | 401 | `PROVIDER_EMAIL_UNVERIFIED` | Provider email is not verified |
| 314 | 400 | `PROVIDER_EMAIL_REQUIRED` | Provider email is required |
| 315 | 401 | `PROVIDER_TOKEN_INVALID` | Provider identity token is invalid |
| 316 | 403 | `PASSWORD_AUTHENTICATION_REQUIRED` | Password authentication is not configured for this account |
| 317 | 500 | `USER_ROLE_NOT_CONFIGURED` | User role is not configured |
| 318 | 500 | `OAUTH_PROVIDER_CONFIGURATION_INVALID` | OAuth provider configuration is invalid |
| 319 | 502 | `OAUTH_PROVIDER_KEYS_UNAVAILABLE` | OAuth provider signing keys are unavailable |
| 320 | 400 | `SOCIAL_SELF_INTERACTION` | A user cannot follow or block themselves |
| 321 | 403 | `SOCIAL_INTERACTION_BLOCKED` | This social interaction is blocked |
| 330 | 404 | `CLUB_NOT_FOUND` | Club not found |
| 331 | 403 | `CLUB_ACCESS_FORBIDDEN` | Club access denied |
| 332 | 404 | `MEMBERSHIP_NOT_FOUND` | Club membership not found |
| 333 | 409 | `MEMBERSHIP_CONFLICT` | Club membership operation is not allowed |
| 340 | 500 | `EMAIL_SEND_FAILED` | Failed to send email |
| 341 | 500 | `OUTBOX_PAYLOAD_SERIALIZATION_FAILED` | Failed to create event payload |
| 350 | 404 | `MODERATION_REPORT_NOT_FOUND` | Moderation report not found |
| 351 | 400 | `MODERATION_ACTION_INVALID` | Moderation action is invalid |
| 352 | 400 | `MODERATION_REPORT_STATE_INVALID` | Moderation report state is invalid |
| 353 | 500 | `MODERATION_EVIDENCE_FAILED` | Failed to create moderation evidence |
| 354 | 400 | `MODERATION_TARGET_INVALID` | Moderation target is invalid |
| 355 | 400 | `OAUTH_DELETION_PROOF_REQUIRED` | Fresh OAuth deletion proof is required |
| 356 | 403 | `OAUTH_DELETION_IDENTITY_MISMATCH` | OAuth deletion proof does not belong to the current account |
| 357 | 502 | `OAUTH_PROVIDER_UNAVAILABLE` | OAuth provider is temporarily unavailable |
| 360 | 403 | `AGE_REQUIREMENT_NOT_MET` | Account does not meet the minimum age requirement |
| 361 | 503 | `LEGAL_DOCUMENTS_UNAVAILABLE` | Current legal documents are not configured |
| 362 | 409 | `LEGAL_DOCUMENT_VERSION_MISMATCH` | Legal document version or locale is out of date |
| 363 | 428 | `LEGAL_ACCEPTANCE_REQUIRED` | Required legal documents have not been accepted |
| 390 | 400 | `VALIDATION_ERROR` | Validation failed |
| 391 | 409 | `RESOURCE_CONFLICT` | Resource conflict |
| 392 | 500 | `SERVER_ERROR` | Unexpected server error |
| 393 | 400 | `INVALID_PARAMETER` | Request parameter is invalid |
| 394 | 400 | `INVALID_REQUEST` | Request is invalid |
| 395 | 401 | `AUTHENTICATION_REQUIRED` | Authentication is required |
| 396 | 403 | `ACCESS_DENIED` | Access to this resource is denied |

## debate-service

Kod blokları: `400–409` Debate, `410–419` Participant, `420–429` Club, `430–439` Content, `440–449` Vote, `450–459` Voice, `470–479` Moderation, `490–499` Common.

| Code | HTTP | Base class | Enum adı | Mesaj |
|---:|---:|---|---|---|
| 400 | 404 | `DebateException` | `DEBATE_NOT_FOUND` | Debate not found |
| 401 | 403 | `DebateException` | `DEBATE_NOT_LIVE` | Debate is not live |
| 402 | 403 | `DebateException` | `DEBATE_ACCESS_FORBIDDEN` | You do not have access to this debate |
| 403 | 400 | `DebateException` | `DEBATE_STATE_INVALID` | Invalid debate state for this operation |
| 404 | 409 | `DebateException` | `DEBATE_CAPACITY_REACHED` | Debate has reached maximum participant capacity |
| 405 | 403 | `DebateException` | `CREATOR_PERMISSION_REQUIRED` | Only the creator can perform this action |
| 406 | 403 | `DebateException` | `MANAGEMENT_PERMISSION_REQUIRED` | Only creator or moderator can perform this action |
| 407 | 409 | `DebateException` | `DEBATE_DEBATER_CAPACITY_REACHED` | Debate has reached maximum debater capacity |
| 410 | 403 | `ParticipantException` | `PARTICIPATION_REQUIRED` | You are not a participant of this debate |
| 411 | 409 | `ParticipantException` | `PARTICIPANT_CONFLICT` | Participant is already in this debate |
| 412 | 403 | `ParticipantException` | `PARTICIPANT_KICKED` | Kicked participants cannot rejoin this debate |
| 413 | 400 | `ParticipantException` | `PARTICIPANT_NOT_KICKED` | Participant is not kicked |
| 414 | 409 | `ParticipantException` | `PARTICIPANT_STATE_INVALID` | Invalid participant state for this operation |
| 415 | 403 | `ParticipantException` | `OBSERVER_ACTION_FORBIDDEN` | Observers cannot perform this action |
| 416 | 409 | `ParticipantException` | `CREATOR_ROLE_PROTECTED` | Cannot remove creator role |
| 417 | 403 | `ParticipantException` | `INVITATION_NOT_ALLOWED` | User cannot be invited to this debate |
| 420 | 404 | `ClubException` | `CLUB_NOT_FOUND` | Club not found |
| 421 | 403 | `ClubException` | `CLUB_ACCESS_FORBIDDEN` | Club access denied |
| 422 | 400 | `ClubException` | `CLUB_SCOPE_INVALID` | Invalid club debate scope |
| 423 | 400 | `ClubException` | `CLUB_ID_IMMUTABLE` | Club id cannot be changed after debate creation |
| 430 | 403 | `ArgumentException` / `ChatException` | `CONTENT_OWNER_REQUIRED` | You can only modify your own content |
| 431 | 404 | `ArgumentException` | `ARGUMENT_NOT_FOUND` | Argument not found |
| 432 | 404 | `ChatException` | `MESSAGE_NOT_FOUND` | Message not found |
| 433 | 400 | `ReactionException` | `REACTION_ALREADY_EXISTS` | You have already reacted to this argument |
| 434 | 404 | `ReactionException` | `REACTION_NOT_FOUND` | Reaction not found |
| 435 | 404 | `TagException` | `TAG_NOT_FOUND` | Tag not found |
| 436 | 400 | `ReactionException` | `REACTION_TYPE_INVALID` | Reaction emoji is invalid or unsupported |
| 440 | 403 | `VoteException` | `OBSERVER_SIDE_REQUIRED` | Only OBSERVER-side participants can vote |
| 441 | 403 | `VoteException` | `VOTING_NOT_OPEN` | Voting is not open for this debate |
| 442 | 400 | `VoteException` | `VOTING_STATE_INVALID` | Invalid voting state for this operation |
| 443 | 400 | `VoteException` | `SELF_VOTE_FORBIDDEN` | Participants cannot vote for themselves |
| 444 | 400 | `VoteException` | `MVP_CANDIDATE_INELIGIBLE` | MVP candidate must be an accepted FOR or AGAINST participant |
| 450 | 503 | `VoiceException` | `VOICE_PROVIDER_UNAVAILABLE` | Voice provider is unavailable |
| 451 | 403 | `VoiceException` | `VOICE_ACTION_FORBIDDEN` | You are not allowed to perform this voice action |
| 452 | 409 | `VoiceException` | `VOICE_SPEAKER_CAPACITY_REACHED` | Voice stage has reached maximum speaker capacity |
| 470 | 400 | `ModerationException` | `MODERATION_TARGET_INVALID` | Moderation target is invalid |
| 471 | 500 | `ModerationException` | `MODERATION_EVIDENCE_FAILED` | Failed to create moderation evidence |
| 490 | 400 | Common | `VALIDATION_ERROR` | Validation failed |
| 491 | 409 | Common | `RESOURCE_CONFLICT` | Resource conflict |
| 492 | 500 | Common | `SERVER_ERROR` | Unexpected server error |
| 493 | 400 | Common | `INVALID_PARAMETER` | Request parameter is invalid |
| 494 | 400 | Common | `INVALID_REQUEST` | Request is invalid |
| 495 | 401 | Common | `AUTHENTICATION_REQUIRED` | Authentication is required |
| 496 | 403 | Common | `ACCESS_DENIED` | Access to this resource is denied |

## file-service

Kod blokları: `500–509` File, `510–519` Club, `570–579` Moderation (ayrılmış), `590–599` Common. File-service moderation cleanup için client'a özel moderation business code yoktur; cleanup event'i idempotent çalışır.

| Code | HTTP | Base class | Enum adı | Mesaj |
|---:|---:|---|---|---|
| 500 | 404 | `FileException` | `FILE_NOT_FOUND` | File not found |
| 501 | 413 | `FileException` | `FILE_TOO_LARGE` | File exceeds maximum allowed size |
| 502 | 415 | `FileException` | `UNSUPPORTED_FILE_TYPE` | File type is not supported |
| 503 | 403 | `FileException` | `FILE_ACCESS_FORBIDDEN` | You do not have permission to access this file |
| 504 | 400 | `FileException` | `FILE_STATE_INVALID` | File is not in a confirmable state |
| 510 | 403 | `ClubException` | `CLUB_ACCESS_FORBIDDEN` | Club access denied |
| 590 | 400 | Common | `VALIDATION_ERROR` | Validation failed |
| 591 | 409 | Common | `RESOURCE_CONFLICT` | Resource conflict |
| 592 | 500 | Common | `SERVER_ERROR` | Unexpected server error |
| 593 | 400 | Common | `INVALID_PARAMETER` | Request parameter is invalid |
| 594 | 400 | Common | `INVALID_REQUEST` | Request is invalid |
| 595 | 401 | Common | `AUTHENTICATION_REQUIRED` | Authentication is required |
| 596 | 403 | Common | `ACCESS_DENIED` | Access to this resource is denied |

## notification-service

Kod blokları: `600–609` Notification, `670–679` Moderation (ayrılmış), `690–699` Common. Notification moderation consumer'ı client'a moderation business code üretmez; bilinmeyen veya eksik kararları yok sayar.

| Code | HTTP | Base class | Enum adı | Mesaj |
|---:|---:|---|---|---|
| 600 | 404 | `NotificationException` | `NOTIFICATION_NOT_FOUND` | Notification not found |
| 690 | 400 | Common | `VALIDATION_ERROR` | Validation failed |
| 691 | 409 | Common | `RESOURCE_CONFLICT` | Resource conflict |
| 692 | 500 | Common | `SERVER_ERROR` | Unexpected server error |
| 693 | 400 | Common | `INVALID_PARAMETER` | Request parameter is invalid |
| 694 | 400 | Common | `INVALID_REQUEST` | Request is invalid |
| 695 | 401 | Common | `AUTHENTICATION_REQUIRED` | Authentication is required |
| 696 | 403 | Common | `ACCESS_DENIED` | Access to this resource is denied |

## api-gateway

Kod blokları: `700–709` Authentication, `710–719` Rate limit.

| Code | HTTP | Enum adı | Mesaj |
|---:|---:|---|---|
| 700 | 401 | `AUTHENTICATION_REQUIRED` | Authentication is required |
| 701 | 401 | `INVALID_TOKEN` | Access token is invalid or expired |
| 710 | 429 | `RATE_LIMIT_EXCEEDED` | Too many requests |

## Moderation client hata davranışı

Report endpoint'lerinde client'ın görebileceği moderation kodları servis sınırlarına göre ayrılır:

| Servis | Kod aralığı | Kod | HTTP | Kullanım |
|---|---:|---|---:|---|
| `user-service` | 350 | `MODERATION_REPORT_NOT_FOUND` | 404 | Admin report detail veya action hedefi bulunamadığında |
| `user-service` | 351 | `MODERATION_ACTION_INVALID` | 400 | Geçersiz content/user action, eksik medya veya geçersiz süre gönderildiğinde |
| `user-service` | 352 | `MODERATION_REPORT_STATE_INVALID` | 400 | Report lifecycle için geçersiz geçiş yapıldığında |
| `user-service` | 353 | `MODERATION_EVIDENCE_FAILED` | 500 | Profil veya club evidence'ı oluşturulamadığında |
| `user-service` | 354 | `MODERATION_TARGET_INVALID` | 400 | Report target metadata'sı eksik veya geçersiz olduğunda |
| `debate-service` | 470 | `MODERATION_TARGET_INVALID` | 400 | Debate, chat veya argument target formatı geçersiz olduğunda |
| `debate-service` | 471 | `MODERATION_EVIDENCE_FAILED` | 500 | Debate/chat/argument evidence'ı oluşturulamadığında |

Report hedefinin artık mevcut olmaması normal domain kodlarıyla da dönebilir: user-service için `USER_NOT_FOUND` (310) veya `CLUB_NOT_FOUND` (330), debate-service için `DEBATE_NOT_FOUND` (400), `ARGUMENT_NOT_FOUND` (431) veya `MESSAGE_NOT_FOUND` (432). Chat ve argument report'larında erişim yoksa `DEBATE_ACCESS_FORBIDDEN` (402) döner.

Ban uygulanan session'lar user-service'ten `ACCOUNT_LOCKED` (307) veya authentication akışına bağlı erişim hatası alabilir. Client session'ı kapatmalı ve kullanıcıya mevcut moderation notification'ını göstermelidir.

Moderation kodları servisler arasında ortak numeric değer paylaşmaz; client `code` alanını stabil anahtar olarak, `businessErrorCode` alanını servis bağlamındaki numeric değer olarak kullanmalıdır.

## Kaldırılan adlandırmalar

`CLUB_SYNC_UNAVAILABLE`, `INVALID_DEBATE_STATUS`, `ONLY_OBSERVER_CAN_VOTE`, `LIVEKIT_API_ERROR`, `DATA_INTEGRITY_ERROR`, `INTERNAL_ERROR`, `ACTIVATION_TOKEN_INVALID`, `DEBATE_ACCESS_DENIED`, `CLUB_ACCESS_DENIED`, `FILE_ACCESS_DENIED`, `NOT_OWNER` ve tekil leaf exception sınıfları yeni contract'ta kullanılmaz.
