# AGENTS.md — file-service

> Port: 8082 | Package: `com.founder.fileservice` | DB: PostgreSQL (`file_db`) + S3-compatible storage (MinIO dev / Cloudflare R2 prod)
> Kafka: **Producer + Consumer** — Producer: Outbox pattern + Debezium CDC → `profile-picture.events`, `club-banner.events` | Consumer: `user.events`, `club.events`, `moderation.file.events`

---

## 1. Kurallar

- **HeaderAuthFilter** downstream auth — X-Gateway-Secret doğrular, X-User-* header'larını okur
- **UserPrincipal** — `record(Integer id, Collection authorities)`; e-posta auth header'ı taşınmaz
- **Cross-service FK YASAK** — userId sadece plain `Integer`, user verisine erişmez
- **MapStruct** — DTO ↔ Entity dönüşümleri sadece mapper üzerinden
- **BaseEntity** — `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY`
- **External calls outside `@Transactional`** — `FilePersistenceHelper` ile @Transactional DB işlemleri ayrıştırılır, S3 çağrıları TX dışında tutulur
- **@Lazy self-injection YASAK** — Tüm @Transactional DB işlemleri `FilePersistenceHelper` component'inde toplanır
- **PESSIMISTIC_WRITE YOK** — Application-level idempotency + PG UNIQUE constraint yeterli
- **Presigned URL pattern** — Client S3'e direkt yükler (upload URL) / direkt indirir (download URL)
- **Profile picture events:** confirm → `ProfilePictureUploadedEvent` publish (userId, profilePictureUrl, objectKey)
- **Club banner events:** confirm → `ClubBannerUploadedEvent` publish (clubId, fileId, bannerUrl, objectKey)
- **S3-compatible storage** — profile picture ve Club banner metadata'sı aynı yapılandırılabilir profiles bucket içinde tutulur
- **File lifecycle:** PENDING → (confirm → COMPLETED) | (cleanup → FAILED) | (delete → DELETED)
- **FileValidator:** Extension + MIME compatibility + size validation. Sadece image types (png, jpeg, gif, webp)
- **R2-ready:** S3Config separate presigner endpoint, configurable path-style access, conditional bucket auto-creation
- **Generic STORAGE_* env vars** — `STORAGE_ENDPOINT`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` (MinIO defaults)

---

## 2. Servis Dizin Yapısı

```
com.founder.fileservice/
├── FileServiceApplication.java
├── config/
│   ├── KafkaConfig.java                    ← DefaultErrorHandler + DLT
│   ├── OpenApiConfig.java                  ← Swagger/OpenAPI configuration
│   ├── S3Config.java                       ← S3Client + S3Presigner (dynamic path-style, separate presigner endpoint)
│   ├── S3BucketInitializer.java            ← ApplicationRunner — bucket auto-create (dev only)
│   └── TopicConfig.java                    ← profile-picture/club-banner/moderation.file topic ve DLT tanımları
├── controller/
│   ├── club/ClubBannerController.java      ← Club banner endpoints
│   └── profile/ProfilePictureController.java ← Profile picture endpoints
├── dto/
│   ├── request/{club,profile}/
│   └── response/{club,profile}/
├── entity/
│   ├── BaseEntity.java                     ← createdAt, updatedAt, deleted
│   ├── club/{ClubBannerMetadata,ClubMembershipAccess}.java
│   ├── profile/ProfilePictureMetadata.java ← @Table(name="profile_picture_metadata"), userId, objectKey, status, expiresAt
│   ├── FileStatus.java                     ← PENDING, COMPLETED, FAILED, DELETED (PG native enum)
│   └── outbox/
│       ├── OutboxEvent.java                ← Outbox event entity
│       └── EventType.java                  ← PROFILE_PICTURE_UPLOADED, PROFILE_PICTURE_DELETED, CLUB_BANNER_UPLOADED, CLUB_BANNER_DELETED (has eventClass)
├── event/
│   ├── club/{ClubBannerUploadedEvent,ClubBannerDeletedEvent}.java   ← upload: clubId, fileId, bannerUrl, objectKey
│   └── profile/{ProfilePictureUploadedEvent,ProfilePictureDeletedEvent}.java ← upload: userId, profilePictureUrl, objectKey
├── exception/
│   ├── error/
│   │   ├── BaseException.java
│   │   ├── club/ClubException.java
│   │   └── file/FileException.java
│   └── handler/
│       ├── BusinessErrorCodes.java         ← Domain, security and generic error codes
│       ├── DomainExceptionHandler.java     ← @Order(1), domain handler
│       ├── GlobalExceptionHandler.java     ← @Order(), catch-all
│       ├── ExceptionResponse.java           ← Canonical error response record
│       ├── ErrorResponseFactory.java        ← Canonical response factory
│       └── ErrorResponseWriter.java         ← Security JSON response writer
├── kafka/
│   ├── consumer/
│   │   ├── user/UserEventConsumer.java     ← @KafkaListener(user.events, groupId=file-user-sync)
│   │   ├── club/ClubEventConsumer.java     ← @KafkaListener(club.events, groupId=file-club-sync)
│   │   └── moderation/ModerationContentActionConsumer.java ← @KafkaListener(moderation.file.events, groupId=file-moderation-content-sync)
│   ├── inbound/
│   │   ├── club/{ClubDeletedEvent,ClubMembershipEvent}.java
│   │   ├── moderation/{ProfilePictureRemovalRequestedEvent,ClubBannerRemovalRequestedEvent}.java
│   │   ├── profile/ProfileUpdatedEvent.java
│   │   └── user/{UserCreatedEvent,UserDeactivatedEvent,UserReactivatedEvent,UserDeletedEvent,UserUpdatedEvent}.java
│   └── outbox/
│       └── OutboxHelper.java              ← Outbox DB kayıt (saveOutbox only)
├── properties/
│   └── S3Properties.java                  ← @ConfigurationProperties(prefix="file") — Storage, Upload, Presign, Cleanup records
├── repository/
│   ├── club/{ClubBannerRepository,ClubMembershipAccessRepository}.java
│   ├── profile/ProfilePictureRepository.java ← expired/failed queries
│   └── outbox/
│       └── OutboxEventRepository.java     ← deleteByCreatedAtBefore
├── scheduler/
│   ├── FileCleanupScheduler.java          ← PENDING (5min), FAILED (10min) cleanup
│   └── OutboxCleanupScheduler.java        ← 7 day retention, 24h interval
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── SecurityConfig.java                ← HeaderAuthFilter + Swagger public
│   └── UserPrincipal.java                 ← record(id, authorities)
└── service/
    ├── club/{ClubAccessService,ClubBannerService}.java
    ├── profile/ProfilePictureService.java ← FilePersistenceHelper kullanır, confirm sonrası eski resimleri temizler, outbox publish
    ├── S3Service.java                     ← Presigned URLs, bucket adı s3Properties'den okunur
    ├── FilePersistenceHelper.java         ← @Transactional DB işlemleri, @Lazy self-injection yerine
    ├── FileValidator.java                 ← Extension + MIME + size validation (image types only)
    └── FileCleanupService.java            ← Per-item TX, S3 delete outside TX, user delete cleanup

src/main/resources/
├── application.yml                        ← spring.application.name + config.import
└── db/migration/
    ├── V1__profile_picture_metadata.sql    ← file_status enum, profile_picture_metadata
    ├── V2__club_banner_and_access.sql      ← club_banner_metadata, club_membership_access ve index'ler
    └── V3__outbox.sql                       ← outbox_events
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Boot 4.0.5 | Framework |
| PostgreSQL 17 | Primary DB (file_db) |
| Flyway | DB Migration |
| MapStruct 1.6.3 | DTO ↔ Entity mapping |
| Kafka 7.6.1 | Event producer (profile-picture.events, club-banner.events) + consumer (user.events, club.events, moderation.file.events) |
| AWS SDK v2 2.31.8 | S3-compatible storage (MinIO / Cloudflare R2) |

---

## 4. Servis İçeriği Hakkında Özet

File-service; profil resmi ve Club banner yükleme/indirme/silme işlemlerini presigned URL pattern'i ile yönetir. S3-compatible storage (MinIO dev / Cloudflare R2 prod) içinde yapılandırılabilir profiles bucket kullanır. Profil resmi onayı `ProfilePictureUploadedEvent`, Club banner onayı `ClubBannerUploadedEvent` üretir; moderasyon content-action consumer'ı (`moderation.file.events` → `file-moderation-content-sync`) kaldırma taleplerinde nesneyi S3'ten siler ve `ProfilePictureDeletedEvent` / `ClubBannerDeletedEvent` üretir. user-service ilgili event'leri consume ederek UserProfile veya Club projection'ını günceller.

### API Endpoints

| Method | Path | Auth | Açıklama |
|--------|------|------|----------|
| POST | `/files/profile-pictures` | Header | Presigned upload URL oluştur (profil resmi) |
| POST | `/files/profile-pictures/{fileId}/confirm` | Header | Profil resmi onayı |
| DELETE | `/files/profile-pictures` | Header | Authenticated kullanıcının profil resmini ve S3 objesini siler |

| POST | `/files/clubs/{clubId}/banner` | Header | Club banner için presigned upload URL oluştur |
| POST | `/files/clubs/{clubId}/banner/{fileId}/confirm` | Header | Club banner upload'ını doğrula ve event üret |
| DELETE | `/files/clubs/{clubId}/banner` | Header | Banner manager yetkisiyle club banner'ı ve S3 objesini siler |

### Entities

| Entity | Key Fields |
|--------|-----------|
| ProfilePictureMetadata | id, userId, originalName, objectKey (unique), contentType, sizeBytes, status (FileStatus), expiresAt |
| ClubBannerMetadata | id, clubId, uploadedByUserId, originalName, objectKey (unique), contentType, sizeBytes, status, expiresAt |
| ClubMembershipAccess | clubId, userId, role, status — banner manager yetkisi için local projection |
| OutboxEvent | id, aggregateId, aggregateType, payloadType, payload, createdAt |

### Kafka Events

| Event | Trigger |
|-------|---------|
| ProfilePictureUploadedEvent | confirmProfilePicture() — S3 HEAD doğrulama sonrası |
| ProfilePictureDeletedEvent | deleteProfilePicture() ve moderation content-action (ProfilePictureRemovalRequestedEvent) |
| ClubBannerUploadedEvent | confirmClubBanner() — S3 HEAD doğrulama sonrası |
| ClubBannerDeletedEvent | DELETE /clubs/{clubId}/banner ve moderation content-action (ClubBannerRemovalRequestedEvent) |

> Event publishing flow: Service → OutboxHelper.saveOutbox() (same @Transactional) → Debezium CDC → Kafka

### Outbox Pattern

```
ProfilePictureService veya ClubBannerService save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → aggregate type'a göre `profile-picture.events` veya `club-banner.events`
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```

### File Upload Flow

```
1. Client → POST /files/profile-pictures veya /files/clubs/{clubId}/banner → ilgili service requestUploadUrl()
   → FileValidator.preValidate() (extension + MIME + size, image types only)
   → saveNewMetadata() (PG, PENDING) — @Transactional via persistenceHelper
   → S3Service.generatePresignedUploadUrl() — OUTSIDE TX
   → Response: metadata + uploadUrl

2. Client → PUT directly to S3 (presigned URL)

3. Client → ilgili confirm endpoint'i → S3 HEAD doğrulaması
   → S3Service.headObject() verify existence — OUTSIDE TX
   → confirmPendingAndPublish() (PG, COMPLETED + ilgili outbox event'i) — @Transactional via persistenceHelper
   → S3Service.generatePresignedDownloadUrl() — OUTSIDE TX
   → Response: metadata + downloadUrl

4. Kafka → user-service consumer → UserProfile veya Club.bannerRef auto-update
```

### BusinessErrorCodes

| Code | HTTP Status | Description |
|------|-------------|-------------|
| 500 | 404 NOT_FOUND | File not found |
| 501 | 413 CONTENT_TOO_LARGE | File exceeds maximum allowed size |
| 502 | 415 UNSUPPORTED_MEDIA_TYPE | File type is not supported |
| 503 | 403 FORBIDDEN | You do not have permission to access this file |
| 504 | 400 BAD_REQUEST | File is not in a confirmable state |
| 510 | 403 FORBIDDEN | Club access denied |
| 590 | 400 BAD_REQUEST | Validation failed |
| 591 | 409 CONFLICT | Resource conflict |
| 592 | 500 INTERNAL_SERVER_ERROR | Unexpected server error |
| 593 | 400 BAD_REQUEST | Request parameter is invalid |
| 594 | 400 BAD_REQUEST | Request is invalid |
| 595 | 401 UNAUTHORIZED | Authentication is required |
| 596 | 403 FORBIDDEN | Access to this resource is denied |

### File Cleanup Schedulers

| Scheduler | Interval | Cleanup |
|-----------|----------|---------|
| cleanupExpiredPendingFiles | 5 min (configurable) | PENDING + expired → S3 delete + mark FAILED |
| cleanupFailedFiles | 10 min (configurable) | FAILED → S3 delete + soft delete |
| cleanupOldOutboxEvents | 24h | Outbox events older than 7 days → delete |

### S3 Key Structure

| Type | Object Key Pattern |
|------|--------------------|
| Profile picture | `users/{userId}/profile-picture` (sabit key; `ProfilePictureService` `"users/" + userId + "/profile-picture"` üretir) |
| Club banner | `clubs/{clubId}/banner` (sabit key; `ClubBannerService` `"clubs/" + clubId + "/banner"` üretir) |

### Cross-Service Communication

| Direction | Protocol | Endpoint | Purpose |
|-----------|----------|----------|---------|
| file-service → Kafka | Async (Debezium CDC) | `profile-picture.events` topic | Profile picture uploaded/deleted events |
| file-service → Kafka | Async (Debezium CDC) | `club-banner.events` topic | Club banner uploaded/deleted events |
| user-service → Kafka | Async (Debezium CDC) | `user.events`, `club.events` topics | User hard-delete and club lifecycle events → file-service sync |
| user-service → Kafka | Async (Debezium CDC) | `moderation.file.events` topic | Moderation content-action removal requests → file-service sync |

### S3Properties Configuration

```yaml
file:
  storage:
    endpoint: ${STORAGE_ENDPOINT:http://localhost:9000}
    presign-endpoint: ${STORAGE_PRESIGN_ENDPOINT:}
    access-key: ${STORAGE_ACCESS_KEY:minioadmin}
    secret-key: ${STORAGE_SECRET_KEY:minioadmin}
    profiles-bucket: ${STORAGE_PROFILES_BUCKET:debate-app-profiles}
    region: ${STORAGE_REGION:us-east-1}
    path-style-access: ${STORAGE_PATH_STYLE:true}
    auto-create-buckets: ${STORAGE_AUTO_CREATE:true}
  upload:
    max-file-size-bytes: ${STORAGE_MAX_FILE_SIZE:5242880}
    presign:
      upload-expiry-seconds: 300
      download-expiry-seconds: 900
  cleanup:
    batch-size: 50
    pending-interval-ms: 300000
    failed-interval-ms: 600000
```

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Dosya sürümleme | Aynı dosya adıyla tekrar yükleme desteği |
| Toplu dosya yükleme | Batch upload endpoint (çoklu presigned URL) |

---

## 6. Test Özeti ve Eksik Kısımlar

**122 test (104 unit + 18 IT, 21 sınıf)** — 0 failure

### Mevcut Testler

| Kategori | Sınıf | Test Sayısı | Kapsam |
|----------|-------|-------------|--------|
| Unit | FileValidatorTest | image validation, MIME, size, profile picture restrictions |
| Unit | ProfilePictureServiceTest | Upload URL, confirm + cleanup + outbox publish, ownership |
| Unit | ClubBannerServiceTest / ClubAccessServiceTest | Club banner upload/confirm and manager access |
| Unit | FileCleanupServiceTest | Pending/failed cleanup, user cleanup, other profile cleanup, S3 delete outside TX |
| Unit | UserEventConsumerTest | UserDeleted event handling, unknown event |
| Unit | BusinessErrorCodesTest | Error code enum verification |
| Integration | ProfilePictureControllerIT | All profile picture endpoints, real MinIO round-trip |
| Integration | ClubBannerControllerIT | Club banner upload and confirmation endpoints |

### Test Altyapısı

| Dosya | Açıklama |
|-------|----------|
| `application-test.yml` | Testcontainers PG + MinIO config |
| `PostgresTestContainer` | Singleton PG container |
| `MinioTestContainer` | GenericContainer with the pinned ARM64-capable `ghcr.io/coollabsio/minio:RELEASE.2025-10-15T17-29-55Z` image |
| `BaseIT` | Base integration test class |
| `TestKafkaConfig` | NoOp KafkaTemplate |

---

## 7. Güncel Sorunlar ve Buglar

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | MinIO presigned PUT Content-Type enforcement test edilmedi — R2 geçişinde doğrulanmalı | LOW |
