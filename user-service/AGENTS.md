# AGENTS.md — user-service

> Port: 8081 | Package: `com.founder.userservice` | DB: PostgreSQL (`user_db`)
> Kafka: **Producer + Consumer** — Producer: Outbox pattern + Debezium CDC → `user.events`, `social.events`, `club.events` | Consumer: `profile-picture.events`, `club-banner.events`

---

## 1. Kurallar

- **HeaderAuthFilter** downstream auth — X-Gateway-Secret doğrular, X-User-* header'larını okur
- **UserPrincipal** — `record(Integer id, Collection authorities)`; e-posta auth header'ı taşınmaz
- **JwtService** — sadece token generate (register/authenticate endpoint'leri)
- `/auth/**` endpoint'ler public (gateway JWT kontrolü yapmaz)
- **Refresh Token**: Opaque UUID, DB-stored (`refresh_tokens`), 7 gün expiry, token rotation
- **Logout**: Refresh token revoke, access token doğal expire (blacklist yok)
- **MapStruct** — DTO ↔ Entity dönüşümleri sadece mapper üzerinden
- **BaseEntity** — `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY`
- **Username:** Register'da zorunlu (`@Size(3-30)`, `@Pattern(a-zA-Z0-9_)`), `existsByUserName()` uniqueness kontrolü, `GET /auth/check-username` availability endpoint
- **Password:** Min 8, max 16 karakter, en az 1 büyük harf, 1 küçük harf, 1 rakam, 1 özel karakter
- **Email:** Jakarta `@Email` + regex pattern sıkılaştırma
- Token: 6 haneli numeric kod, 10 dakika expiry, `SecureRandom`
- TokenStatus: `PENDING`, `USED`, `EXPIRED`, `REVOKED`
- TokenType: `ACTIVATION`, `PASSWORD_RESET`, `EMAIL_CHANGE`

---

## 2. Servis Dizin Yapısı

```
com.founder.userservice/
├── UserServiceApplication.java
├── config/
│   ├── JacksonConfig.java
│   ├── KafkaConfig.java                   ← user, social ve club event topic ayarları
│   ├── OpenApiConfig.java
│   ├── ResendConfig.java                  ← RestClient bean (Resend HTTP API)
│   └── TopicConfig.java                   ← user, social ve club topic/DLT tanımları
├── controller/
│   ├── authentication/AuthenticationController.java ← /auth/** (public)
│   ├── profile/{ProfileController,UserProfileController}.java
│   ├── social/SocialGraphController.java ← /users/{id}/follow ve /users/{id}/block
│   ├── club/ClubController.java ← /clubs/** (club ve membership lifecycle)
│   └── user/UserController.java ← /user/me/** (authenticated)
├── dto/
│   ├── request/{authentication,club,profile,user}/
│   └── response/{authentication,club,profile,user}/
├── entity/
│   ├── BaseEntity.java                    ← createdAt, updatedAt, deleted
│   ├── authentication/{RefreshToken,Token,TokenStatus,TokenType}.java
│   ├── club/                              ← Club ve membership entity'leri
│   ├── outbox/{OutboxEvent,EventType}.java
│   ├── profile/UserProfile.java
│   ├── role/Role.java
│   ├── social/{FollowRelation,BlockRelation}.java
│   └── user/User.java                     ← implements UserDetails
├── event/
│   ├── club/
│   ├── profile/ProfileUpdatedEvent.java
│   ├── social/
│   └── user/
├── exception/
│   ├── error/{authentication,club,email,social,user}/
│   └── handler/
│       ├── BusinessErrorCodes.java        ← Domain, security and generic error codes
│       ├── GlobalExceptionHandler.java    ← Validation + generic
│       ├── UserExceptionHandler.java      ← User domain handler @Order(1)
│       ├── ExceptionResponse.java          ← Canonical error response record
│       ├── ErrorResponseFactory.java       ← Canonical response factory
│       └── ErrorResponseWriter.java        ← Security JSON response writer
├── kafka/
│   ├── consumer/profile/ProfilePictureEventConsumer.java ← @KafkaListener(profile-picture.events, groupId=user-file-profile-sync) → UserProfile auto-update
│   ├── consumer/club/ClubBannerEventConsumer.java ← @KafkaListener(club-banner.events, groupId=user-file-club-sync) → Club banner sync
│   ├── outbox/
│   │   ├── OutboxCleanupScheduler.java   ← @Scheduled(1h) outbox cleanup
│   │   └── OutboxHelper.java             ← user, social ve club aggregate outbox kayıtları
│   └── inbound/{club,profile}/            ← file-service event DTO'ları
├── mapper/{club,event,profile,user}/      ← DTO/entity/event mappings
├── repository/{authentication,club,outbox,profile,role,social,user}/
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
| Kafka 7.6.1 | Event producer (`user.events`, `social.events`, `club.events`) + consumer (`profile-picture.events`, `club-banner.events`) |
| jjwt 0.12.6 | JWT generation |
| Thymeleaf | Email template'leri |
| RestClient (Spring) | Resend HTTP API ile email gönderimi |
| Actuator | Health + info endpoints |

---

## 4. Servis İçeriği Hakkında Özet

User-service; kayıt, giriş, hesap aktivasyonu, user CRUD, profil yönetimi, social graph, Club/membership lifecycle'ı, email/password değişikliği ve hesap silme işlemlerini yönetir. Kafka üzerinden user, social ve club aggregate event'leri publish eder. Email gönderimi Thymeleaf template'leri ile asenkron yapılır. file-service'ten gelen `profile-picture.events` ve `club-banner.events` topic'lerini consume ederek UserProfile ve Club projection'larını günceller.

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
| PUT | `/user/me/profile` | Header | Profil güncelleme (bio, education, location) — profilePictureId YOK |
| POST | `/user/me/change-email` | Header | Email değişiklik talebi |
| POST | `/user/me/confirm-email` | Header | Email değişiklik onayı |
| POST | `/user/me/change-password` | Header | Şifre değişiklik talebi |
| POST | `/user/me/confirm-password` | Header | Şifre değişiklik onayı |

### Club Endpoints

| Method | Path | Auth | Açıklama |
|--------|------|------|----------|
| POST | `/clubs` | Header | Club oluşturur ve creator membership'i açar |
| GET | `/clubs` | Header | Soft-delete edilmemiş club'ları sayfalar; membership gerekmez |
| GET | `/clubs/search` | Header | Başlığa göre aktif club'ları sayfalar |
| GET | `/clubs/participated` | Header | `userId` için `ACCEPTED` üyeliği bulunan club'ları isteğe bağlı `role` filtresiyle sayfalar |
| GET | `/clubs/{clubId}` | Header | Club profilini döner; private club da okunabilir |
| PATCH | `/clubs/{clubId}` | Header | Creator club profilini günceller |
| DELETE | `/clubs/{clubId}` | Header | Creator club'ı soft-delete eder |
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
| User | id, firstName, lastName, userName (unique, NOT NULL), birthDate, email (unique), password, accountLocked, enabled, accountStatus, roles (ManyToMany → Role) |
| UserProfile | id, userId, bio, education, location, profilePictureId |
| Token | id, token, type (TokenType), status (TokenStatus), createdAt, expiresAt, validatedAt, user (ManyToOne → User) |
| RefreshToken | id, token (UUID), status (TokenStatus), createdAt, expiresAt, user (ManyToOne → User) |
| Role | id, name (USER, ADMIN) |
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

> Event publishing flow: Service → OutboxHelper.saveOutbox() (same @Transactional) → Debezium CDC → Kafka

Social event outbox kayıtlarında `aggregateType=social`, `aggregateId=minUserId:maxUserId` kullanılır. Bu değer Kafka key olarak aynı kullanıcı çifti arasındaki event sırasını korur. Debezium EventRouter bu aggregate type'ı `social.events` topic'ine route eder. Outbox UUID'si Debezium tarafından `__EventId__` Kafka header'ına taşınır; teknik event ID sosyal payload'a eklenmez.

### Profile Picture Event Bridge

file-service `profile-picture.events` topic'ine `ProfilePictureUploadedEvent(userId, profilePictureUrl, objectKey)` publish eder → user-service consume eder → `ProfileService.updateProfilePicture()` → UserProfile.profilePictureId = profilePictureUrl (artık URL) → mevcut `ProfileUpdatedEvent` outbox flow'u → debate-service'e yayılır.

### Outbox Pattern
```
Service.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → aggregate type'a göre `user.events`, `social.events` veya `club.events`
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```

### Deactivation/Hard Delete

- `POST /user/me/deactivate` → `accountStatus=DEACTIVATED` ve `UserDeactivatedEvent`; login ile `ACTIVE` durumuna döner.
- `DELETE /user/me` → hard delete: fiziksel silme (password gerekli) → `UserDeletedEvent`.
- Deactivation follow/block kayıtlarını silmez; aktif sosyal sorgular deactivated kullanıcıları dışlar.
- Hard delete PostgreSQL `ON DELETE CASCADE` ile sosyal ilişkileri fiziksel olarak temizler.
- Hard delete PostgreSQL `ON DELETE CASCADE` ile club membership satırlarını da fiziksel olarak temizler; Club kaydı açık kalır.
- Sosyal ilişki komutları follow/block kayıtlarını fiziksel olarak siler; soft delete ilişki lifecycle'ı olarak kullanılmaz.

### BusinessErrorCodes

| Code | HTTP Status | Description |
|------|-------------|-------------|
| 300 | 401 | Bad credentials |
| 301 | 400 | Activation token invalid |
| 302 | 404 | User not found |
| 303 | 409 | User already exists |
| 304 | 400 | Account already activated |
| 305 | 400 | Password mismatch |
| 306 | 400 | Incorrect password |
| 307 | 401 | Refresh token invalid/expired |
| 308 | 403 | Account disabled |
| 309 | 403 | Account locked |
| 310 | 400 | Self social interaction |
| 311 | 403 | Blocked user interaction |
| 312 | 404 | Club not found |
| 313 | 403 | Club access denied |
| 314 | 404 | Club membership not found |
| 315 | 409 | Club membership conflict |
| 316 | 500 | Email send failed |
| 317 | 400 | Validation error |
| 318 | 409 | Data integrity error |
| 319 | 500 | Internal error |

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Password Reset via Email | Şifre sıfırlama email'i ile |
| Account Lockout Policy | Başarısız giriş denemesi limiti |

---

## 6. Test Özeti

**126 test** — 0 failure

| Kategori | Sınıf | Test Sayısı | Kapsam |
|----------|-------|-------------|--------|
| Unit | AuthenticationServiceTest | register (email+userName uniqueness), authenticate, activate, resend, refreshToken, logout |
| Unit | RefreshTokenServiceTest | create, rotate, validate, revoke, revokeAll |
| Unit | UserServiceTest | CRUD, delete, email/password change, userName uniqueness |
| Unit | ProfileServiceTest | getProfile, updateProfile, updateProfilePicture (event bridge) |
| Unit | JwtServiceTest | token generation |
| Unit | UserMapperTest | toUser, toResponse, update, patch |
| Unit | ProfilePictureEventConsumerTest | ProfilePictureUploadedEvent handling, UserProfile auto-update |
| Unit | SocialGraphServiceTest | follow/unfollow/block/unblock, idempotency, self/block kuralları, follow cleanup ve outbox event'leri |
| Unit | ClubServiceTest / ClubMembershipMappingTest | Club CRUD, public/private join, invite, accept/decline, leave, kick/unkick, moderator ve LAZY ilişki mapping'i |
| Unit | ClubMapperTest / ClubEventMapperTest | Club response ve event mapping'leri |
| Unit | ClubBannerEventConsumerTest | file-service banner event bridge ve Club.bannerRef güncellemesi |
| Integration | AuthenticationControllerIT | register/authenticate/activate/refresh/logout endpoints |
| Integration | UserControllerIT | GET/PUT/PATCH/DELETE /me |
| Integration | ProfileControllerIT | GET/PUT /me/profile, GET /users/{id}/profile, follow/block relationship context ve domain error'ları |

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

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | Debezium connector hardcoded `admin/1234` credentials — prod'da dedicated replication user gerekli | MEDIUM |
