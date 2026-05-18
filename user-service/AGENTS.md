# AGENTS.md — user-service

> Port: 8081 | Package: `com.founder.userservice` | DB: PostgreSQL (`user_db`)
> Kafka: **Producer** — Outbox pattern + Debezium CDC → `user.events` topic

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
- **Password:** Min 8, max 128 karakter, en az 1 büyük harf, 1 küçük harf, 1 rakam, 1 özel karakter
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
│   └── BeanConfig.java                    ← Bean tanımları
├── controller/
│   ├── AuthenticationController.java      ← /auth/** (public)
│   └── UserController.java                ← /user/me/** (authenticated)
├── dto/
│   ├── request/                           ← Java records + Jakarta Validation
│   │   ├── AuthenticationRequest.java     ← Login
│   │   ├── RegistrationRequest.java       ← Kayıt
│   │   ├── RefreshTokenRequest.java       ← Refresh/Logout
│   │   ├── DeleteAccountRequest.java      ← Hesap silme (password)
│   │   ├── EmailChangeRequest.java        ← Email değişiklik talebi
│   │   ├── EmailChangeConfirmRequest.java ← Email onayı
│   │   ├── PasswordChangeRequest.java     ← Şifre değişiklik talebi
│   │   ├── PasswordChangeConfirmRequest.java ← Şifre onayı
│   │   ├── UserUpdateRequest.java         ← Full update
│   │   └── UserPatchRequest.java          ← Partial update
│   └── response/
│       ├── AuthenticationResponse.java    ← JWT token
│       └── UserResponse.java              ← User info
├── entity/
│   ├── BaseEntity.java                    ← createdAt, updatedAt, deleted
│   ├── user/
│   │   ├── User.java                      ← implements UserDetails
│   │   ├── UserProfile.java               ← bio, education, location, avatar
│   │   ├── Token.java                     ← Aktivasyon/reset token'ları
│   │   ├── TokenType.java                 ← ACTIVATION, PASSWORD_RESET, EMAIL_CHANGE
│   │   └── TokenStatus.java              ← PENDING, USED, EXPIRED, REVOKED
│   └── role/
│       └── Role.java                      ← USER, ADMIN
│   └── outbox/
│       ├── OutboxEvent.java               ← Outbox event entity
│       └── EventType.java                 ← 5 değer (USER_CREATED, USER_UPDATED, PROFILE_UPDATED, USER_SOFT_DELETED, USER_DELETED)
├── exception/
│   ├── error/                             ← 6 domain exception
│   └── handler/
│       ├── GlobalExceptionHandler.java    ← Validation + generic
│       ├── UserExceptionHandler.java      ← User domain handler
│       └── ExceptionResponse.java
├── kafka/
│   ├── TopicConfig.java                  ← NewTopic bean (user.events, 3 partitions)
│   ├── outbox/
│   │   ├── OutboxHelper.java             ← Outbox DB kayıt (saveOutbox only)
│   │   └── OutboxProcessor.java          ← @Scheduled(2s) outbox → KafkaTemplate.send() blocking
│   └── event/                            ← 5 event record
│       ├── UserCreatedEvent.java              ← enabled alanı içerir
│       ├── UserUpdatedEvent.java              ← enabled alanı içerir
│       ├── ProfileUpdatedEvent.java
│       ├── UserSoftDeletedEvent.java
│       └── UserDeletedEvent.java
├── mapper/
│   ├── UserMapper.java                    ← DTO ↔ Entity
│   └── EventMapper.java                   ← Entity → Kafka event record
├── repository/
│   ├── user/
│   │   ├── UserRepository.java            ← findByEmail, existsByEmail
│   │   ├── UserProfileRepository.java     ← findByUserId
│   │   ├── RefreshTokenRepository.java    ← findByTokenAndStatus, revokeAllByUserId
│   │   └── TokenRepository.java           ← token CRUD
│   └── role/
│       └── RoleRepository.java            ← findByName
│   └── outbox/
│       └── OutboxEventRepository.java     ← Outbox event JPA
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── UserPrincipal.java                 ← record(id, email, authorities)
│   ├── JwtService.java                    ← generateToken() only
│   ├── SecurityConfig.java                ← HeaderAuthFilter + public /auth/**
│   └── UserDetailsServiceImpl.java        ← Email ile User yükle
└── service/
    ├── AuthenticationService.java         ← register, authenticate, activate, resendActivation, refreshToken, logout
    ├── RefreshTokenService.java           ← create, validateAndRotate, revoke, revokeAll
    ├── UserService.java                   ← CRUD, profile, email/password, soft/hard delete
    └── EmailService.java                  ← Async email (Thymeleaf)

src/main/resources/
├── application.yml                        ← spring.application.name + config.import
├── db/migration/
│   ├── V1__create_enums.sql               ← token_type, token_status
│   ├── V2__create_tables.sql              ← role, users, user_role, tokens
│   ├── V3__create_user_profiles.sql       ← user_profiles
│   ├── V4__create_refresh_tokens.sql      ← refresh_tokens
│   └── V5__create_outbox_events.sql       ← outbox_events tablosu
└── templates/
    ├── activate_account.html              ← Aktivasyon email şablonu
    ├── email_change.html                  ← Email değişiklik şablonu
    └── password_change.html               ← Şifre değişiklik şablonu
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
| JavaMailSender | Email gönderimi (MailDev) |

---

## 4. Servis İçeriği Hakkında Özet

User-service; kayıt, giriş, hesap aktivasyonu, user CRUD, profil yönetimi, email/password değişikliği ve hesap silme işlemlerini yönetir. Kafka üzerinden user event'leri publish eder. Email gönderimi Thymeleaf template'leri ile asenkron yapılır.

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
| ProfileUpdatedEvent | Profil güncelleme |
| UserSoftDeletedEvent | delete() (soft, default) |
| UserDeletedEvent | deletePermanently() (hard, ?permanent=true) |

> Event publishing flow: Service → OutboxHelper.saveOutbox() (same @Transactional) → Debezium CDC → Kafka

### Outbox Pattern
```
Service.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → Kafka "user.events" topic
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```
Service.save() + OutboxHelper.saveOutbox() — same @Transactional
    → COMMIT
    → OutboxProcessor (@Scheduled 2s) → SELECT unprocessed → KafkaTemplate.send().get() blocking → markProcessed
    → On failure: event remains unprocessed, retried next cycle
```

### Soft/Hard Delete

- `DELETE /user/me` (default) → soft delete: `enabled=false`, `deleted=true` → `UserSoftDeletedEvent`
- `DELETE /user/me?permanent=true` → hard delete: fiziksel silme (password gerekli) → `UserDeletedEvent`

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Password Reset via Email | Şifre sıfırlama email'i ile |
| Account Lockout Policy | Başarısız giriş denemesi limiti |

---

## 6. Test Özeti ve Eksik Kısımlar

49 test mevcut (13 unit + 2 security + 4 mapper + 7 refresh + 23 service).

### Mevcut Testler

| Kategori | Sınıf | Test Sayısı | Kapsam |
|----------|-------|-------------|--------|
| Unit | AuthenticationServiceTest | 13 | register (email+userName uniqueness), authenticate, activate, resend, refreshToken, logout |
| Unit | RefreshTokenServiceTest | 7 | create, rotate, validate, revoke, revokeAll |
| Unit | UserServiceTest | 23 | CRUD, delete, email/password change, userName uniqueness (update+patch) |
| Unit | JwtServiceTest | 2 | token generation |
| Unit | UserMapperTest | 4 | toUser (userName+birthDate), toResponse, update, patch |
| Integration | AuthenticationControllerIT | 13 | register/authenticate/activate/refresh/logout endpoints |
| Integration | UserControllerIT | 8 | GET/PUT/PATCH/DELETE /me, flows |

### Test Altyapısı

| Dosya | Açıklama |
|-------|----------|
| `application-test.yml` | Test profile: Testcontainers PG, ayrı JWT secret |
| `PostgresTestContainer` | Singleton PG container |
| `BaseIT` | Base integration test class |
| `TestMailConfig` | NoOp JavaMailSender |
| `TestKafkaConfig` | NoOp KafkaTemplate |

---

## 7. Güncel Sorunlar ve Buglar

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | Debezium connector hardcoded `admin/1234` credentials — prod'da dedicated replication user gerekli | MEDIUM |
