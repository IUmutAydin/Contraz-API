# AGENTS.md — user-service

> Port: 8081 | Package: `com.founder.userservice` | DB: PostgreSQL (`user_db`)
> Kafka: **Producer + Consumer** — Producer: Outbox pattern + Debezium CDC → `user.events`, `social.events`, `club.events`, `moderation.events`, `moderation.debate.events`, `moderation.file.events` | Consumer: `profile-picture.events`, `club-banner.events`, `moderation.events`

---

## 1. Kurallar

- **HeaderAuthFilter** downstream auth — X-Gateway-Secret doğrular, X-User-* header'larını okur
- **UserPrincipal** — `record(Integer id, Collection authorities)`; e-posta auth header'ı taşınmaz
- **JwtService** — sadece token generate (register/authenticate endpoint'leri)
- `/auth/**` endpoint'ler public (gateway JWT kontrolü yapmaz)
- **Rol guard:** `ModerationController` ve admin moderation endpoint'leri `@PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")`; saf ADMIN işlemleri `hasRole('ADMIN')`
- **Refresh Token**: Opaque UUID, DB-stored (`refresh_tokens`), 7 gün expiry, token rotation
- **Logout**: Refresh token revoke, access token doğal expire (blacklist yok)
- **MapStruct** — DTO ↔ Entity dönüşümleri sadece mapper üzerinden
- **BaseEntity** — `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY`
- **Username:** Register'da zorunlu (`@Size(3-30)`, `@Pattern(a-zA-Z0-9_)`), `existsByUserName()` uniqueness kontrolü, `GET /auth/check-username` availability endpoint
- **Password:** Min 8, max 16 karakter, en az 1 büyük harf, 1 küçük harf, 1 rakam, 1 özel karakter; OAuth hesapları password olmadan (passwordless) açılır
- **Email:** Jakarta `@Email` + regex pattern sıkılaştırma
- Token: 6 haneli numeric kod, 10 dakika expiry, `SecureRandom`
- TokenStatus: `PENDING`, `USED`, `EXPIRED`, `REVOKED`
- TokenType: `ACTIVATION`, `PASSWORD_RESET`, `EMAIL_CHANGE`

---

## 2. Servis Dizin Yapısı

```text
com.founder.userservice/
├── UserServiceApplication.java
├── config/
│   ├── JacksonConfig.java
│   ├── KafkaConfig.java                   ← user, social, club ve moderation event topic ayarları
│   ├── OpenApiConfig.java
│   ├── ResendConfig.java                  ← RestClient bean (Resend HTTP API)
│   ├── TopicConfig.java                   ← user/social/club + moderation trio topic/DLT tanımları
│   ├── ClockConfig.java
│   ├── LegalDocumentProperties.java
│   ├── OAuthProviderConfig.java
│   └── OAuthProviderProperties.java
├── controller/
│   ├── authentication/AuthenticationController.java ← /auth/** (public, forgot/reset dahil)
│   ├── oauth/OAuthAuthenticationController.java     ← /auth/oauth (sign-in, onboarding)
│   ├── legal/{LegalDocumentController,LegalAcceptanceController}.java ← /auth/legal-documents, /user/me/legal-acceptances
│   ├── moderation/ModerationController.java         ← /admin/moderation (reports + actions)
│   ├── profile/{ProfileController,UserProfileController}.java
│   ├── social/SocialGraphController.java ← /users/{id}/follow ve /users/{id}/block
│   ├── club/ClubController.java ← /clubs/** (club ve membership lifecycle)
│   └── user/UserController.java ← /user/me/** (authenticated)
├── dto/
│   ├── request/{authentication,club,legal,moderation,profile,user}/
│   └── response/{authentication,club,legal,moderation,profile,user}/
├── entity/
│   ├── BaseEntity.java                    ← createdAt, updatedAt, deleted
│   ├── authentication/{RefreshToken,Token,TokenStatus,TokenType}.java
│   ├── club/                              ← Club ve membership entity'leri
│   ├── legal/{LegalAcceptance,LegalDocumentKey}.java
│   ├── moderation/{ModerationReport,ModerationReportStatus,ModerationTargetType,ModerationContentAction,ModerationActionDecision,ModerationUserAction}.java
│   ├── oauth/{OAuthIdentity,OAuthProvider,OAuthRevocationJob,OAuthRevocationTokenType}.java
│   ├── outbox/{OutboxEvent,EventType}.java
│   ├── profile/UserProfile.java
│   ├── role/Role.java
│   ├── social/{FollowRelation,BlockRelation}.java
│   └── user/User.java                     ← implements UserDetails
├── event/
│   ├── club/
│   ├── moderation/                        ← 4 moderation event + evidence sınıfları
│   ├── profile/ProfileUpdatedEvent.java
│   ├── social/
│   └── user/
├── exception/
│   ├── error/{authentication,club,email,legal,moderation,oauth,social,user}/
│   └── handler/
│       ├── BusinessErrorCodes.java        ← Domain, security and generic error codes
│       ├── GlobalExceptionHandler.java    ← Validation + generic
│       ├── DomainExceptionHandler.java    ← Domain handler @Order(1)
│       ├── ExceptionResponse.java          ← Canonical error response record
│       ├── ErrorResponseFactory.java       ← Canonical response factory
│       └── ErrorResponseWriter.java        ← Security JSON response writer
├── kafka/
│   ├── consumer/profile/ProfilePictureEventConsumer.java ← @KafkaListener(profile-picture.events, groupId=user-file-profile-sync) → UserProfile auto-update
│   ├── consumer/club/ClubBannerEventConsumer.java ← @KafkaListener(club-banner.events, groupId=user-file-club-sync) → Club banner sync
│   ├── consumer/moderation/ModerationEventConsumer.java ← @KafkaListener(moderation.events, groupId=user-moderation-sync)
│   ├── outbox/
│   │   ├── OutboxCleanupScheduler.java   ← @Scheduled(1h) outbox cleanup
│   │   └── OutboxHelper.java             ← user, social, club ve moderation aggregate outbox kayıtları
│   └── inbound/{club,moderation,profile}/
│       ├── club/{ClubBannerUploadedEvent,ClubBannerDeletedEvent}.java
│       ├── moderation/ModerationReportCreatedEvent.java
│       └── profile/{ProfilePictureUploadedEvent,ProfilePictureDeletedEvent}.java
├── mapper/{club,event,moderation,oauth,profile,user}/
├── repository/{authentication,club,legal,moderation,oauth,outbox,profile,role,social,user}/
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── UserPrincipal.java                 ← record(id, authorities)
│   ├── JwtService.java                    ← generateToken() only
│   ├── SecurityConfig.java                ← HeaderAuthFilter + public /auth/**
│   └── UserDetailsServiceImpl.java        ← Email ile User yükle
└── service/
    ├── authentication/{AuthenticationService,RefreshTokenService,RefreshTokenCleanupScheduler,TokenCleanupScheduler}.java
    ├── club/ClubService.java
    ├── email/EmailService.java
    ├── legal/{LegalAcceptanceService,LegalDocumentCatalogService,CurrentLegalDocument,MinimumAgePolicy}.java
    ├── moderation/{ModerationReportService,ModerationContentActionService,ModerationUserActionService}.java
    ├── oauth/{OAuthAuthenticationService,OAuthAccountService,OAuthAccountDeletionService,OAuthRevocationJobService,OAuthRevocationScheduler,OAuthRevocationCipher,JwksTokenVerifier,JwksKeyProvider ve provider adaptörleri}.java
    ├── profile/ProfileService.java
    ├── social/SocialGraphService.java
    └── user/UserService.java
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Boot 4.0.5 | Framework |
| PostgreSQL 17 | Primary DB (user_db) |
| Flyway | DB Migration |
| MapStruct 1.6.3 | DTO ↔ Entity mapping |
| Kafka 7.6.1 | Event producer (`user.events`, `social.events`, `club.events`, `moderation.events`, `moderation.debate.events`, `moderation.file.events`) + consumer (`profile-picture.events`, `club-banner.events`, `moderation.events`) |
| jjwt 0.12.6 | JWT generation |
| Nimbus JOSE (JWKS) | Google/Apple OIDC identity token doğrulama (`JwksTokenVerifier`, `JwksKeyProvider`) |
| Thymeleaf | Email template'leri |
| RestClient (Spring) | Resend HTTP API ile email gönderimi |
| Actuator | Health + info endpoints |

---

## 4. Servis İçeriği Hakkında Özet

User-service; kayıt, giriş, hesap aktivasyonu, user CRUD, profil yönetimi, social graph, Club/membership lifecycle'ı, email/password değişikliği, hesap silme, moderation (report CRUD + user ban + admin rol yönetimi), legal kabul akışı (TERMS_OF_SERVICE/COMMUNITY_GUIDELINES anlık belge + kabul kaydı; `require-acceptance-for-registration` toggle ve `MinimumAgePolicy` yaş eşiği) ve OAuth entry'yi (Google/Apple identity token JWKS doğrulaması; passwordless kullanıcıları; revoke job'ları `OAUTH_REVOCATION_ENCRYPTION_KEY` ile şifreli eski token verisiyle `OAuthRevocationJob` kuyruğunda) yönetir. Kafka üzerinden user, social, club ve moderation aggregate event'leri publish eder. Email gönderimi Thymeleaf template'leri ile asenkron yapılır. file-service'ten gelen `profile-picture.events` ve `club-banner.events` topic'lerini consume ederek UserProfile ve Club projection'larını günceller; `moderation.events` üzerindeki MODERATION_REPORT_CREATED kayıtlarını `user-moderation-sync` grubuyla tüketir.

### API Endpoints

| Method | Path | Auth | Açıklama |
|--------|------|------|----------|
| POST | `/auth/register` | Public | Kayıt (firstName, lastName, userName, birthDate, email, password) |
| POST | `/auth/authenticate` | Public | Giriş → JWT + Refresh Token |
| POST | `/auth/refresh` | Public | Refresh token ile yeni token çifti |
| POST | `/auth/logout` | Public | Refresh token revoke |
| GET | `/auth/activate-account` | Public | Hesap aktivasyonu (token) |
| GET | `/auth/check-username` | Public | Username availability check |
| POST | `/auth/resend-activation` | Public | Aktivasyon email tekrar gönder |
| POST | `/auth/forgot-password` | Public | Şifre sıfırlama talebi (email kodu) |
| POST | `/auth/reset-password` | Public | Kod + yeni parola ile şifre sıfırlama |
| POST | `/auth/oauth/sign-in` | Public | Google/Apple identity token ile giriş/kayıt |
| POST | `/auth/oauth/onboarding` | Public | Passwordless hesap onboarding (username/birthDate) |
| GET | `/auth/legal-documents/current` | Public | Güncel TERMS_OF_SERVICE/COMMUNITY_GUIDELINES belgeleri |
| GET/POST | `/user/me/legal-acceptances` | Header | Legal kabul durumu okuma / kabul etme |
| GET | `/user/me` | Header | Kullanıcı bilgisi |
| PUT | `/user/me` | Header | Full güncelleme |
| PATCH | `/user/me` | Header | Kısmi güncelleme |
| POST | `/user/me/deactivate` | Header | Hesabı geri alınabilir şekilde dondurur |
| DELETE | `/user/me` | Header | Parola ile kalıcı hesap silme |
| GET | `/user/me/profile` | Header | Profil bilgisi |
| GET | `/users/{id}/profile` | Header | Public profile lookup by user id; requester relationship context içerir |
| POST | `/users/{id}/follow` | Header | Kullanıcıyı takip et |
| DELETE | `/users/{id}/follow` | Header | Kullanıcıyı takipten çıkar |
| GET | `/user/me/following` | Header | Takip edilen kullanıcıları sayfalı listele |
| GET | `/user/me/followers` | Header | Takipçileri sayfalı listele |
| DELETE | `/users/{id}/followers` | Header | Kendi takipçi listesinden kullanıcıyı çıkar |
| POST | `/users/{id}/block` | Header | Kullanıcıyı engelle; iki yönlü follow ilişkilerini kaldırır |
| DELETE | `/users/{id}/block` | Header | Kullanıcının engelini kaldır |
| GET | `/user/me/blocked` | Header | Engellenen kullanıcıları sayfalı listele |
| GET | `/users/search` | Header | Kullanıcı username/ismiyle sayfalı arama |
| POST | `/users/{id}/profile/reports` | Header | Profil moderation report'u açar |
| POST | `/users/{id}/profile-picture/reports` | Header | Profil resmi moderation report'u açar |
| PUT | `/user/me/profile` | Header | Profil güncelleme (bio, education, location) — profilePictureId YOK |
| POST | `/user/me/change-email` | Header | Email değişiklik talebi |
| POST | `/user/me/confirm-email` | Header | Email değişiklik onayı |
| POST | `/user/me/change-password` | Header | Şifre değişiklik talebi |
| POST | `/user/me/confirm-password` | Header | Şifre değişiklik onayı |
| POST | `/admin/moderation/users/{userId}/ban` | Header | Moderasyon ban'u: hesabı kilitler (`ADMIN`/`MODERATOR`) |
| POST | `/admin/moderation/users/{userId}/unban` | Header | Ban kaldırma (`ADMIN`/`MODERATOR`) |
| PUT | `/admin/users/{userId}/roles/{admin|moderator}` | Header | Rol atama; `role=admin` yalnız ADMIN, `role=moderator` ADMIN/MODERATOR |
| GET | `/admin/moderation/reports` | Header | Sayfalı report listesi (`status` filtresi) |
| GET | `/admin/moderation/reports/{reportId}` | Header | Report detayı |
| POST | `/admin/moderation/reports/{reportId}/dismiss` | Header | Report'u kapatma |
| POST | `/admin/moderation/reports/{reportId}/content-action` | Header | İçerik aksiyonu: debate içerik kaldırma (moderation.debate.events), profil resmi/club banner kaldırma (moderation.file.events), club admin delete |
| POST | `/admin/moderation/reports/{reportId}/user-action` | Header | Kullanıcı aksiyonu: `ModerationUserActionAppliedEvent` publish + ban/unban uygular |

### Club Endpoints

| Method | Path | Auth | Açıklama |
|--------|------|------|----------|
| POST | `/clubs` | Header | Club oluşturur ve creator membership'i açar |
| GET | `/clubs` | Header | Soft-delete edilmemiş club'ları sayfalar; membership gerekmez |
| GET | `/clubs/search` | Header | Başlığa göre aktif club'ları sayfalar |
| GET | `/clubs/{clubId}/members/invite-search` | Header | Invite edilecek kullanıcı için silinmiş kullanıcıları hariç sayfalı arama |
| POST | `/clubs/{clubId}/reports` | Header | Club moderation report'u açar |
| POST | `/clubs/{clubId}/banner/reports` | Header | Club banner moderation report'u açar |
| GET | `/clubs/participated` | Header | `userId` için `ACCEPTED` üyeliği bulunan club'ları isteğe bağlı `role` filtresiyle sayfalar |
| GET | `/clubs/{clubId}` | Header | Club profilini döner; private club da okunabilir |
| PATCH | `/clubs/{clubId}` | Header | Creator club profilini günceller |
| DELETE | `/clubs/{clubId}` | Header | Creator club'ı soft-delete eder |
| DELETE | `/clubs/admin/{clubId}` | Header | Admin moderation: club'ı soft-delete eder |
| POST | `/clubs/admin/{clubId}/restore` | Header | Admin moderation: soft-delete edilmiş club'ı geri getirir |
| POST | `/clubs/{clubId}/join` | Header | Public join veya private join request |
| POST | `/clubs/{clubId}/members/invite` | Header | Creator/moderator invite'i; membership `MEMBER` + `INVITED` olur |
| POST | `/clubs/{clubId}/members/accept` | Header | Authenticated kullanıcının kendi invite'ını kabul etmesi |
| POST | `/clubs/{clubId}/members/approve/{userId}` | Header | Creator/moderator tarafından `JOIN_REQUESTED` üyeliğin onaylanması |
| POST | `/clubs/{clubId}/members/decline` | Header | Authenticated kullanıcının kendi invite'ını reddetmesi |
| GET | `/clubs/{clubId}/members/me` | Header | Authenticated kullanıcının üyelik rolü ve durumunu döndürür; kayıt yoksa 204 |
| DELETE | `/clubs/{clubId}/members/me` | Header | Accepted üyelikten ayrılma |
| POST | `/clubs/{clubId}/members/{userId}/kick` | Header | Accepted üyeyi kickleme |
| POST | `/clubs/{clubId}/members/{userId}/unkick` | Header | Kicked üyeliği LEFT durumuna alma |
| POST | `/clubs/{clubId}/members/{userId}/moderator` | Header | Moderator atama |
| DELETE | `/clubs/{clubId}/members/{userId}/moderator` | Header | Moderator rolünü kaldırma |
| GET | `/clubs/{clubId}/members` | Header | Tüm authenticated kullanıcılar için opsiyonel status ve role filtreli üyelik listesi; silinmiş kullanıcılar hariç |

### Entities

| Entity | Key Fields |
|--------|-----------|
| User | id, firstName, lastName, userName (unique, NOT NULL), birthDate, email (unique), password (nullable — OAuth passwordless), accountLocked, accountLockedUntil, enabled, accountStatus, roles (ManyToMany → Role), oauthIdentities |
| UserProfile | id, userId, bio, education, location, profilePictureId |
| Token | id, token, type (TokenType), status (TokenStatus), createdAt, expiresAt, validatedAt, user (ManyToOne → User) |
| RefreshToken | id, token (UUID), status (TokenStatus), createdAt, expiresAt, user (ManyToOne → User) |
| Role | id, name (USER, ADMIN, MODERATOR — V1__identity_and_users.sql seed) |
| Club | id, title, description, rules, bannerRef, visibility, creatorUserId, deleted |
| ClubMembership | id, club (ManyToOne LAZY), user (ManyToOne LAZY), role, status |

`ClubMembership.club` ve `ClubMembership.user` ilişkileri `FetchType.LAZY`'dir. User-service migration'ı her iki membership FK'sinde `ON DELETE CASCADE` kullanır. User hesabı hard-delete edilse bile Club satırı creator kimliğini plain integer olarak tuttuğu için silinmez; yalnız ilgili membership satırları cascade ile temizlenir.

### Kafka Events

| Event | Trigger |
|-------|---------|
| UserCreatedEvent | register() |
| UserUpdatedEvent | updateUser(), activate() |
| ProfileUpdatedEvent | Profil güncelleme, profile-picture event bridge |
| UserDeactivatedEvent | deactivate() |
| UserReactivatedEvent | Başarılı login ile dondurulmuş hesabın açılması |
| UserDeletedEvent | deletePermanently() (hard) |
| UserFollowedEvent | Follow komutu |
| UserUnfollowedEvent | Unfollow veya block sırasında follow temizliği |
| UserBlockedEvent | Block komutu |
| UserUnblockedEvent | Unblock komutu |
| ClubCreatedEvent / ClubUpdatedEvent / ClubDeletedEvent | Club oluşturma, güncelleme, soft-delete |
| ClubMemberJoinedEvent / ClubMemberJoinRequestedEvent | Public/private join lifecycle'ı |
| ClubMemberInvitedEvent / ClubMemberAcceptedEvent / ClubMemberDeclinedEvent | Invite ve karar lifecycle'ı |
| ClubMemberLeftEvent / ClubMemberKickedEvent / ClubMemberUnkickedEvent | Üyelikten ayrılma ve kick lifecycle'ı |
| ClubMemberModeratorAssignedEvent / ClubMemberModeratorRemovedEvent | Moderator rol lifecycle'ı |
| DebateContentRemovalRequestedEvent (MODERATION_DEBATE_CONTENT_REMOVAL_REQUESTED) | Report content-action → `moderation.debate` aggregate |
| ProfilePictureRemovalRequestedEvent (MODERATION_PROFILE_PICTURE_REMOVAL_REQUESTED) | Report content-action → `moderation.file` aggregate |
| ClubBannerRemovalRequestedEvent (MODERATION_CLUB_BANNER_REMOVAL_REQUESTED) | Report content-action → `moderation.file` aggregate |
| ModerationUserActionAppliedEvent (MODERATION_USER_ACTION_APPLIED) | Report user-action (ban/karar) → `moderation` aggregate |
| ModerationReportCreatedEvent | Inbound: debate-service `moderation.events` (`MODERATION_REPORT_CREATED`, aggregate `moderation`) → `ModerationEventConsumer` (group `user-moderation-sync`) → `ModerationReportService.saveReport()` ile local report kaydı |

> Event publishing flow: Service → OutboxHelper.saveOutbox() (same @Transactional) → Debezium CDC → Kafka

Social event outbox kayıtlarında `aggregateType=social`, `aggregateId=minUserId:maxUserId` kullanılır. Bu değer Kafka key olarak aynı kullanıcı çifti arasındaki event sırasını korur. Debezium EventRouter bu aggregate type'ı `social.events` topic'ine route eder. Outbox UUID'si Debezium tarafından `__EventId__` Kafka header'ına taşınır; teknik event ID sosyal payload'a eklenmez.

### Profile Picture Event Bridge

file-service `profile-picture.events` topic'ine `ProfilePictureUploadedEvent(userId, profilePictureUrl, objectKey)` publish eder → user-service consume eder → `ProfileService.updateProfilePicture()` → UserProfile.profilePictureId = profilePictureUrl (artık URL) → mevcut `ProfileUpdatedEvent` outbox flow'u → debate-service'e yayılır.

### Outbox Pattern
```
Service.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → aggregate type'a göre `user.events`, `social.events`, `club.events`, `moderation.events`, `moderation.debate.events` veya `moderation.file.events`
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```

Moderation aggregateType → topic eşlemesi: `moderation` → `moderation.events`, `moderation.debate` → `moderation.debate.events`, `moderation.file` → `moderation.file.events` (Debezium EventRouter `${routedByValue}.events`).

### Deactivation/Hard Delete

- `POST /user/me/deactivate` → `accountStatus=DEACTIVATED` ve `UserDeactivatedEvent`; login ile `ACTIVE` durumuna döner.
- `DELETE /user/me` → hard delete: fiziksel silme (password gerekli) → `UserDeletedEvent`.
- Deactivation follow/block kayıtlarını silmez; aktif sosyal sorgular deactivated kullanıcıları dışlar.
- Hard delete PostgreSQL `ON DELETE CASCADE` ile sosyal ilişkileri fiziksel olarak temizler.
- Hard delete PostgreSQL `ON DELETE CASCADE` ile club membership satırlarını da fiziksel olarak temizler; Club kaydı açık kalır.
- Sosyal ilişki komutları follow/block kayıtlarını fiziksel olarak siler; soft delete ilişki lifecycle'ı olarak kullanılmaz.

### BusinessErrorCodes

Hata kodlarının tek doğru kaynağı `BusinessErrorCodes` enum'udur (`exception/handler/BusinessErrorCodes.java`). İnsan tarafından okunabilir katalog kopyası için `docs/api-docs/01-error-codes.md` içindeki `user-service` bölümüne bakın; o tablo enum ile senkron tutulur.

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Gelişmiş lockout policy | Mevcut durum: başarısız login limiti `AuthenticationService` içinde hesaplanır, geçici kilit `accountLockedUntil` ile uygulanır ve ban işlemleri `UserService.banUser()` üzerinden kalıcı kilit atar; geniş politika (IP/credential stuffing) sonrası aşama |

---

## 6. Test Özeti

**386 test (290 unit / 96 IT)** — 0 failure

| Kategori | Sınıf | Kapsam |
|----------|-------|--------|
| Unit | AuthenticationServiceTest | register (email+userName uniqueness), authenticate, activate, resend, refreshToken, logout, forgotPassword/resetPassword, login lockout |
| Unit | OAuthAuthenticationServiceTest / OAuthAccountServiceTest / OAuthAccountDeletionServiceTest | Google/Apple sign-in, onboarding, passwordless account, deletion |
| Unit | JwksTokenVerifierTest / JwksKeyProviderTest / OAuthProviderTokenClientTest / OAuthProviderVerifierTest / OAuthProviderTokenClientWiringTest / OAuthProviderErrorCodeTest | Google/Apple JWKS doğrulama, provider HTTP istemcileri, hata eşleme |
| Unit | OAuthRevocationJobServiceTest / OAuthRevocationSchedulerTest / OAuthRevocationCipherTest | Revoke job lifecycle, şifreli token payload |
| Unit | LegalAcceptanceServiceTest / LegalDocumentCatalogServiceTest / MinimumAgePolicyTest | Legal kabul, belge katalogu, yaş eşiği |
| Unit | ModerationReportServiceTest / ModerationContentActionServiceTest / ModerationUserActionServiceTest | Report kaydı, content/user action, ban + outbox event'leri |
| Unit | RefreshTokenServiceTest, RefreshTokenCleanupSchedulerTest | create, rotate, validate, revoke, revokeAll |
| Unit | UserServiceTest | CRUD, delete, ban/unban, role atama, email/password change, userName uniqueness |
| Unit | ProfileServiceTest | getProfile, updateProfile, updateProfilePicture (event bridge), deleted-picture bridge |
| Unit | JwtServiceTest | token generation |
| Unit | UserMapperTest / ClubMapperTest / ClubEventMapperTest / ClubMembershipMappingTest | toUser, toResponse, update, patch; Club response/event/membership mapping'leri |
| Unit | ProfilePictureEventConsumerTest / ClubBannerEventConsumerTest | uploaded/deleted event handling; UserProfile auto-update, deleted event temizliği |
| Unit | ModerationEventConsumerTest | inbound MODERATION_REPORT_CREATED handling |
| Unit | OutboxHelperTest | outbox save/serialization |
| Unit | SocialGraphServiceTest | follow/unfollow/block/unblock, idempotency, self/block kuralları, follow cleanup ve outbox event'leri |
| Unit | ClubServiceTest | Club CRUD, public/private join, invite, accept/decline, leave, kick/unkick, moderator, admin delete/restore ve LAZY ilişki mapping'i |
| Unit | GlobalExceptionHandlerTest / BusinessErrorCodesTest / ErrorResponseFactoryTest / ErrorResponseWriterTest / KafkaConfigTest / OpenApiConfigTest | Handler eşleme, error codes, response factory/writer, config |
| Integration | AuthenticationControllerIT | register/authenticate/activate/refresh/logout/forgot-password/reset-password endpoints |
| Integration | ClubControllerIT | club membership lifecycle + admin endpoints |
| Integration | UserControllerIT | GET/PUT/PATCH/DELETE /me |
| Integration | ProfileControllerIT | GET/PUT /me/profile, GET /users/{id}/profile, follow/block relationship context ve domain error'ları |
| Integration | ModerationControllerIT | reports CRUD, dismiss, content-action, user-action |
| Integration | LegalAcceptanceControllerIT | legal document + acceptance endpoints |
| Integration | OAuthAuthenticationControllerIT | OAuth sign-in + onboarding |

### Test Altyapısı

| Dosya | Açıklama |
|-------|----------|
| `application-test.yml` | Test profile: Testcontainers PG, ayrı JWT secret |
| `PostgresTestContainer` | Singleton PG container |
| `BaseIT` | Base integration test class |
| `TestResendConfig` | Mock RestClient |
| `TestKafkaConfig` | NoOp KafkaTemplate |

Sosyal grafik integration testleri Testcontainers PostgreSQL üzerinde çalışır. User-service test profilinde Kafka listener'ları otomatik başlatılmaz; sosyal event'ler unit testlerde outbox payload seviyesinde doğrulanır. Liste endpoint'leri aktif kullanıcıları sayfalı olarak döndürür.

---

## 7. Güncel Sorunlar ve Buglar

Yok.
