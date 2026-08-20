# AGENTS.md — user-service

> Port: 8081 | Package: `com.founder.userservice` | DB: PostgreSQL (`user_db`)
> Kafka: **Producer + Consumer** — Producer: Outbox pattern + Debezium CDC → `user.events` topic | Consumer: `profile-picture.events` (user-service-pp-sync)

---

## 1. Kurallar

- **HeaderAuthFilter** downstream auth — X-Gateway-Secret doğrular, X-User-* header'larını okur
- **UserPrincipal** — `record(Integer id, String email, Collection authorities)`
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
│   ├── BeanConfig.java                    ← Bean tanımları
│   ├── KafkaConfig.java                   ← user.events topic (compact)
│   ├── ResendConfig.java                  ← RestClient bean (Resend HTTP API)
│   └── TopicConfig.java                   ← user.events topic (DLT)
├── controller/
│   ├── AuthenticationController.java      ← /auth/** (public)
│   ├── ProfileController.java             ← /user/me/profile/** (authenticated)
│   ├── SocialGraphController.java         ← /users/{id}/follow ve /users/{id}/block (authenticated)
│   ├── UserProfileController.java           ← /users/{id}/profile (authenticated, public lookup by id)
│   └── UserController.java                ← /user/me/** (authenticated)
├── dto/
│   ├── request/
│   │   ├── AuthenticationRequest.java     ← Login
│   │   ├── RegistrationRequest.java       ← Kayıt
│   │   ├── RefreshTokenRequest.java       ← Refresh/Logout
│   │   ├── DeleteAccountRequest.java      ← Hesap silme (password)
│   │   ├── EmailChangeRequest.java        ← Email değişiklik talebi
│   │   ├── EmailChangeConfirmRequest.java ← Email onayı
│   │   ├── PasswordChangeRequest.java     ← Şifre değişiklik talebi
│   │   ├── PasswordChangeConfirmRequest.java ← Şifre onayı
│   │   ├── ProfileUpdateRequest.java      ← Profil güncelleme (bio, education, location) — profilePictureId YOK
│   │   ├── UserUpdateRequest.java         ← Full update
│   │   ├── UserPatchRequest.java          ← Partial update
│   │   └── ResendEmailRequest.java        ← Resend API request body
│   └── response/
│       ├── AuthenticationResponse.java    ← JWT token
│       ├── ProfileRelationshipResponse.java ← requester'a göre sosyal ilişki durumu
│       ├── ProfileResponse.java           ← @Builder, profil ve ilişki bilgisi
│       └── UserResponse.java              ← User info
├── entity/
│   ├── BaseEntity.java                    ← createdAt, updatedAt, deleted
│   ├── user/
│   │   ├── User.java                      ← implements UserDetails
│   │   ├── UserProfile.java               ← bio, education, location, profilePictureId
│   │   ├── RefreshToken.java              ← Opaque UUID refresh token
│   │   ├── Token.java                     ← Aktivasyon/reset token'ları
│   │   ├── TokenType.java                 ← ACTIVATION, PASSWORD_RESET, EMAIL_CHANGE
│   │   └── TokenStatus.java              ← PENDING, USED, EXPIRED, REVOKED
│   ├── role/
│   │   └── Role.java                      ← USER, ADMIN
│   ├── social/
│   │   ├── FollowRelation.java             ← follower → followed ilişkisi
│   │   └── BlockRelation.java              ← blocker → blocked ilişkisi
│   └── outbox/
│       ├── OutboxEvent.java               ← Outbox event entity
│       └── EventType.java                 ← user, profile ve social event tipleri
├── exception/
│   ├── error/                             ← domain exception'lar
│   └── handler/
│       ├── BusinessErrorCodes.java        ← 13 error code (304-317 range)
│       ├── GlobalExceptionHandler.java    ← Validation + generic
│       ├── UserExceptionHandler.java      ← User domain handler @Order(1)
│       └── ExceptionResponse.java
├── kafka/
│   ├── consumer/
│   │   └── ProfilePictureEventConsumer.java ← @KafkaListener(profile-picture.events, groupId=user-service-pp-sync) → UserProfile auto-update
│   ├── outbox/
│   │   ├── OutboxCleanupScheduler.java   ← @Scheduled(1h) outbox cleanup
│   │   └── OutboxHelper.java             ← user ve social_relation aggregate outbox kayıtları
│   ├── inbound/
│   │   └── ProfilePictureUploadedEvent.java ← record(userId, profilePictureUrl, objectKey) — inbound from file-service
│   └── event/                            ← user, profile ve social event record'ları
│       ├── UserCreatedEvent.java
│       ├── UserUpdatedEvent.java
│       ├── ProfileUpdatedEvent.java
│       ├── UserSoftDeletedEvent.java
│       ├── UserDeletedEvent.java
│       ├── UserFollowedEvent.java
│       ├── UserUnfollowedEvent.java
│       ├── UserBlockedEvent.java
│       └── UserUnblockedEvent.java
├── mapper/
│   ├── UserMapper.java                    ← DTO ↔ Entity
│   ├── ProfileMapper.java                 ← ProfileUpdateRequest → UserProfile, UserProfile → ProfileResponse
│   └── EventMapper.java                   ← Entity → Kafka event record
├── repository/
│   ├── user/
│   │   ├── UserRepository.java            ← findByEmail, existsByEmail
│   │   ├── UserProfileRepository.java     ← findByUserId
│   │   ├── RefreshTokenRepository.java    ← findByTokenAndStatus, revokeAllByUserId
│   │   └── TokenRepository.java           ← token CRUD
│   ├── role/
│   │   └── RoleRepository.java            ← findByName
│   └── outbox/
│       └── OutboxEventRepository.java     ← Outbox event JPA
│   ├── social/
│   │   ├── FollowRelationRepository.java  ← aktif follow sorguları
│   │   └── BlockRelationRepository.java   ← aktif block sorguları
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── UserPrincipal.java                 ← record(id, email, authorities)
│   ├── JwtService.java                    ← generateToken() only
│   ├── SecurityConfig.java                ← HeaderAuthFilter + public /auth/**
│   └── UserDetailsServiceImpl.java        ← Email ile User yükle
└── service/
    ├── AuthenticationService.java         ← register, authenticate, activate, resendActivation, refreshToken, logout
    ├── RefreshTokenService.java           ← create, validateAndRotate, revoke, revokeAll
    ├── UserService.java                   ← CRUD, email/password change, soft/hard delete
    ├── ProfileService.java                ← profile CRUD, requester relationship context, profile picture event bridge
    ├── SocialGraphService.java             ← follow, unfollow, block, unblock ve social outbox event'leri
    ├── EmailService.java                  ← Email via Resend HTTP API (Thymeleaf)
    └── TokenCleanupScheduler.java         ← @Scheduled(1h) expired/old token cleanup
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Boot 4.0.5 | Framework |
| PostgreSQL 17 | Primary DB (user_db) |
| Flyway | DB Migration |
| MapStruct 1.6.3 | DTO ↔ Entity mapping |
| Kafka 7.6.1 | Event producer (user.events) |
| jjwt 0.12.6 | JWT generation |
| Thymeleaf | Email template'leri |
| RestClient (Spring) | Resend HTTP API ile email gönderimi |
| Actuator | Health + info endpoints |

---

## 4. Servis İçeriği Hakkında Özet

User-service; kayıt, giriş, hesap aktivasyonu, user CRUD, profil yönetimi, email/password değişikliği ve hesap silme işlemlerini yönetir. Kafka üzerinden user event'leri publish eder. Email gönderimi Thymeleaf template'leri ile asenkron yapılır. file-service'ten gelen `profile-picture.events` topic'ini consume ederek UserProfile profilePictureId alanını otomatik günceller (event bridge).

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
| DELETE | `/user/me` | Header | Soft/hard delete (?permanent=true) |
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

### Entities

| Entity | Key Fields |
|--------|-----------|
| User | id, firstName, lastName, userName (unique, NOT NULL), birthDate, email (unique), password, accountLocked, enabled, roles (ManyToMany → Role) |
| UserProfile | id, userId, bio, education, location, profilePictureId |
| Token | id, token, type (TokenType), status (TokenStatus), createdAt, expiresAt, validatedAt, user (ManyToOne → User) |
| RefreshToken | id, token (UUID), status (TokenStatus), createdAt, expiresAt, user (ManyToOne → User) |
| Role | id, name (USER, ADMIN) |

### Kafka Events

| Event | Trigger |
|-------|---------|
| UserCreatedEvent | register() |
| UserUpdatedEvent | updateUser(), activate() |
| ProfileUpdatedEvent | Profil güncelleme, profile-picture event bridge |
| UserSoftDeletedEvent | delete() (soft, default) |
| UserDeletedEvent | deletePermanently() (hard, ?permanent=true) |
| UserFollowedEvent | Follow komutu |
| UserUnfollowedEvent | Unfollow veya block sırasında follow temizliği |
| UserBlockedEvent | Block komutu |
| UserUnblockedEvent | Unblock komutu |

> Event publishing flow: Service → OutboxHelper.saveOutbox() (same @Transactional) → Debezium CDC → Kafka

Social event outbox kayıtlarında `aggregateType=social_relation`, `aggregateId=minUserId:maxUserId` kullanılır. Bu değer Kafka key olarak aynı kullanıcı çifti arasındaki event sırasını korur. Sosyal event payload'ındaki `eventId`, outbox satırının UUID'siyle aynıdır ve downstream projection idempotency için kullanılır.

### Profile Picture Event Bridge

file-service `profile-picture.events` topic'ine `ProfilePictureUploadedEvent(userId, profilePictureUrl, objectKey)` publish eder → user-service consume eder → `ProfileService.updateProfilePicture()` → UserProfile.profilePictureId = profilePictureUrl (artık URL) → mevcut `ProfileUpdatedEvent` outbox flow'u → debate-service'e yayılır.

### Outbox Pattern
```
Service.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → Kafka "user.events" topic
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```

### Soft/Hard Delete

- `DELETE /user/me` (default) → soft delete: `enabled=false`, `deleted=true` → `UserSoftDeletedEvent`
- `DELETE /user/me?permanent=true` → hard delete: fiziksel silme (password gerekli) → `UserDeletedEvent`
- Soft delete follow/block kayıtlarını silmez; aktif sosyal sorgular silinmiş ilişkileri dışlar.
- Hard delete PostgreSQL `ON DELETE CASCADE` ile sosyal ilişkileri fiziksel olarak temizler.
- Sosyal ilişki komutları follow/block kayıtlarını fiziksel olarak siler; soft delete ilişki lifecycle'ı olarak kullanılmaz.

### BusinessErrorCodes

| Code | HTTP Status | Description |
|------|-------------|-------------|
| 304 | 401 | Bad credentials |
| 305 | 400 | Activation token invalid |
| 307 | 404 | User not found |
| 309 | 409 | User already exists |
| 310 | 400 | Account already activated |
| 311 | 400 | Password mismatch |
| 312 | 400 | Incorrect password |
| 313 | 401 | Refresh token invalid/expired |
| 314 | 403 | Account disabled |
| 315 | 403 | Account locked |
| 316 | 400 | Self social interaction |
| 317 | 403 | Blocked user interaction |

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Password Reset via Email | Şifre sıfırlama email'i ile |
| Account Lockout Policy | Başarısız giriş denemesi limiti |

---

## 6. Test Özeti

**125 test** (80 unit + 45 IT) — 0 failure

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
