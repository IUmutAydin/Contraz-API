# AGENTS.md — file-service

> Port: 8082 | Package: `com.founder.fileservice` | DB: PostgreSQL (`file_db`) + S3-compatible storage (MinIO dev / Cloudflare R2 prod)
> Kafka: **Producer + Consumer** — Producer: Outbox pattern + Debezium CDC → `file.events` topic (3 partitions) | Consumer: `user.events` (file-service-user-sync)
> **Tek sync inter-service REST çağrısı:** debate-service participant check

---

## 1. Kurallar

- **HeaderAuthFilter** downstream auth — X-Gateway-Secret doğrular, X-User-* header'larını okur
- **UserPrincipal** — `record(Integer id, String email, Collection authorities)`
- **Cross-service FK YASAK** — debateId sadece plain `Integer`, debate verisine erişmez
- **MapStruct** — DTO ↔ Entity dönüşümleri sadece mapper üzerinden
- **BaseEntity** — `createdAt`, `updatedAt`, `deleted`. ID: `Integer` + `IDENTITY`
- **External calls outside `@Transactional`** — `FilePersistenceHelper` ile @Transactional DB işlemleri ayrıştırılır, S3/REST çağrıları TX dışında tutulur
- **@Lazy self-injection YASAK** — Tüm @Transactional DB işlemleri `FilePersistenceHelper` component'inde toplanır
- **PESSIMISTIC_WRITE YOK** — Application-level idempotency + PG UNIQUE constraint yeterli
- **Presigned URL pattern** — Client S3'e direkt yükler (upload URL) / direkt indirir (download URL)
- **Profile picture events intentionally omitted** — C4 design decision, profile picture operations outbox event publish etmez
- **S3 dual bucket** — `debateBucket` (debate files) + `profilesBucket` (profile pictures)
- **File lifecycle:** PENDING → (confirm → COMPLETED) | (cleanup → FAILED) | (delete → DELETED)
- **FileValidator:** Extension + MIME compatibility + size validation. Profile pictures sadece image types (png, jpeg, gif, webp)
- **R2-ready:** S3Config separate presigner endpoint, configurable path-style access, conditional bucket auto-creation
- **Generic STORAGE_* env vars** — `STORAGE_ENDPOINT`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY` (MinIO defaults)

---

## 2. Servis Dizin Yapısı

```
com.founder.fileservice/
├── FileServiceApplication.java
├── client/
│   └── DebateClient.java                   ← REST client to debate-service /internal endpoint
├── config/
│   ├── BeanConfig.java                     ← RestClient bean (configurable URL + gateway secret header)
│   ├── KafkaConfig.java                    ← DefaultErrorHandler + DLT (future-proofing, consumer yok)
│   ├── S3Config.java                       ← S3Client + S3Presigner (dynamic path-style, separate presigner endpoint)
│   ├── S3BucketInitializer.java            ← ApplicationRunner — bucket auto-create (dev only)
│   └── TopicConfig.java                    ← file.events (3 partitions) — DLT topic bean yok
├── controller/
│   └── FileController.java                 ← 7 endpoint under /files/
├── dto/
│   ├── request/
│   │   ├── DebateFileUploadRequest.java    ← debateId, fileName, contentType, sizeBytes
│   │   └── ProfilePictureUploadRequest.java ← fileName, contentType, sizeBytes
│   └── response/
│       ├── DebateFileResponse.java         ← @Builder record, uploadUrl/downloadUrl
│       ├── ProfilePictureResponse.java     ← @Builder record, uploadUrl/downloadUrl
│       └── ParticipantResponse.java        ← debate-service'ten (side, role, status, user info)
├── entity/
│   ├── BaseEntity.java                     ← createdAt, updatedAt, deleted
│   ├── DebateFileMetadata.java             ← @Table(name="file_metadata"), debateId, userId, objectKey, status, expiresAt
│   ├── ProfilePictureMetadata.java         ← @Table(name="profile_picture_metadata"), userId, objectKey, status, expiresAt (debateId yok)
│   ├── FileStatus.java                     ← PENDING, COMPLETED, FAILED, DELETED (PG native enum)
│   └── outbox/
│       ├── OutboxEvent.java                ← Outbox event entity
│       └── EventType.java                  ← FILE_UPLOADED, FILE_DELETED (each has eventClass)
├── event/
│   ├── FileUploadedEvent.java              ← fileId, debateId, userId, originalName, objectKey, contentType, sizeBytes
│   └── FileDeletedEvent.java               ← fileId, debateId, userId, objectKey
├── exception/
│   ├── error/
│   │   ├── FileNotFoundException.java
│   │   ├── FileOwnershipException.java
│   │   ├── FileTooLargeException.java
│   │   ├── ParticipantCheckException.java
│   │   └── UnsupportedFileTypeException.java
│   └── handler/
│       ├── BusinessErrorCodes.java         ← 8 code (500-599 range)
│       ├── FileExceptionHandler.java       ← @Order(1), domain handler
│       ├── GlobalExceptionHandler.java     ← @Order(), catch-all
│       └── ExceptionResponse.java
├── kafka/
│   ├── consumer/
│   │   └── UserEventConsumer.java         ← @KafkaListener(user.events, groupId=file-service-user-sync)
│   ├── inbound/
│   │   └── UserDeletedEvent.java          ← record(userId) — inbound from user-service
│   └── outbox/
│       └── OutboxHelper.java              ← Outbox DB kayıt (saveOutbox only)
├── mapper/
│   ├── DebateFileMapper.java              ← MapStruct (toResponseWithUploadUrl, toResponseWithDownloadUrl, toUploadedEvent, toDeletedEvent)
│   └── ProfilePictureMapper.java          ← MapStruct (toResponseWithUploadUrl, toResponseWithDownloadUrl)
├── properties/
│   └── S3Properties.java                  ← @ConfigurationProperties(prefix="file") — Storage, Upload, Presign, Cleanup records
├── repository/
│   ├── DebateFileMetadataRepository.java  ← Pessimistic lock, expired/failed queries
│   ├── ProfilePictureRepository.java      ← Pessimistic lock, expired/failed queries
│   └── outbox/
│       └── OutboxEventRepository.java     ← deleteByCreatedAtBefore
├── scheduler/
│   ├── FileCleanupScheduler.java          ← PENDING (5min), FAILED (10min) cleanup
│   └── OutboxCleanupScheduler.java        ← 7 day retention, 24h interval
├── security/
│   ├── HeaderAuthFilter.java              ← X-Gateway-Secret doğrula
│   ├── SecurityConfig.java                ← HeaderAuthFilter + Swagger public
│   └── UserPrincipal.java                 ← record(id, email, authorities)
└── service/
    ├── DebateFileService.java             ← FilePersistenceHelper kullanır, external calls outside TX
    ├── ProfilePictureService.java         ← FilePersistenceHelper kullanır, confirm sonrası eski resimleri temizler
    ├── S3Service.java                     ← Dual bucket, presigned URLs, bucket adları s3Properties'den okunur
    ├── FilePersistenceHelper.java         ← @Transactional DB işlemleri (13 metod), @Lazy self-injection yerine
    ├── FileValidator.java                 ← Extension + MIME + size validation
    └── FileCleanupService.java            ← Per-item TX, S3 delete outside TX, user delete cleanup

src/main/resources/
├── application.yml                        ← spring.application.name + config.import
└── db/migration/
    └── V1__create_file_metadata_and_outbox.sql  ← file_status enum, file_metadata, profile_picture_metadata, outbox_events
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Boot 4.0.5 | Framework |
| PostgreSQL 17 | Primary DB (file_db) |
| Flyway | DB Migration |
| MapStruct 1.6.3 | DTO ↔ Entity mapping |
| Kafka 7.6.1 | Event producer (file.events) + consumer (user.events) |
| AWS SDK v2 2.31.8 | S3-compatible storage (MinIO / Cloudflare R2) |
| RestClient | Sync inter-service call to debate-service |

---

## 4. Servis İçeriği Hakkında Özet

File-service; dosya yükleme/indirme işlemlerini presigned URL pattern'i ile yönetir. S3-compatible storage (MinIO dev / Cloudflare R2 prod) üzerinde dual bucket yapısı kullanır: `debateBucket` (debate dosyaları) + `profilesBucket` (profil resimleri). Debate dosyaları için debate-service'e REST ile participant check yapar — monorepoda tek sync inter-service çağrı. Debate file upload/delete işlemleri outbox pattern ile Kafka'ya publish edilir; profil resmi işlemleri bilinçli olarak event publish etmez.

### API Endpoints

| Method | Path | Auth | Açıklama |
|--------|------|------|----------|
| POST | `/files/debates` | Header | Presigned upload URL oluştur (debate file) |
| POST | `/files/debates/{fileId}/confirm` | Header | Debate file yükleme onayı |
| GET | `/files/debates/debate/{debateId}` | Header | Debate dosyalarını listele |
| DELETE | `/files/debates/{fileId}` | Header | Debate dosya sil |
| POST | `/files/profile-pictures` | Header | Presigned upload URL oluştur (profil resmi) |
| POST | `/files/profile-pictures/{fileId}/confirm` | Header | Profil resmi onayı |
| DELETE | `/files/profile-pictures/{fileId}` | Header | Profil resmi sil |

### Entities

| Entity | Key Fields |
|--------|-----------|
| DebateFileMetadata | id, debateId, userId, originalName, objectKey (unique), contentType, sizeBytes, status (FileStatus), expiresAt |
| ProfilePictureMetadata | id, userId, originalName, objectKey (unique), contentType, sizeBytes, status (FileStatus), expiresAt |
| OutboxEvent | id, aggregateId, aggregateType, payloadType, payload, createdAt |

### Kafka Events

| Event | Trigger |
|-------|---------|
| FileUploadedEvent | confirmDebateFile() — S3 HEAD doğrulama sonrası |
| FileDeletedEvent | delete() — debate file soft delete |

> Event publishing flow: Service → OutboxHelper.saveOutbox() (same @Transactional) → Debezium CDC → Kafka
> Profile picture operations intentionally do NOT publish outbox events.

### Outbox Pattern

```
DebateFileService.save() + OutboxHelper.saveOutbox() — same @Transactional
    → Debezium CDC (PostgreSQL logical replication) → Kafka Connect → Kafka "file.events" topic
    → OutboxCleanupScheduler: periodically deletes processed outbox events older than 7 days
```

### File Upload Flow

```
1. Client → POST /files/debates → DebateFileService.requestDebateFileUploadUrl()
   → DebateClient.getParticipant() (REST → debate-service internal endpoint)
   → FileValidator.preValidate() (extension + MIME + size)
   → saveNewMetadata() (PG, PENDING) — @Transactional via persistenceHelper
   → S3Service.generatePresignedUploadUrl() — OUTSIDE TX
   → Response: metadata + uploadUrl

2. Client → PUT directly to S3 (presigned URL)

3. Client → POST /files/debates/{fileId}/confirm → DebateFileService.confirmDebateFile()
   → S3Service.headObject() verify existence — OUTSIDE TX
   → confirmPendingAndPublish() (PG, COMPLETED + outbox) — @Transactional via persistenceHelper
   → S3Service.generatePresignedDownloadUrl() — OUTSIDE TX
   → Response: metadata + downloadUrl
```

### BusinessErrorCodes

| Code | HTTP Status | Description |
|------|-------------|-------------|
| 500 | 404 NOT_FOUND | File not found |
| 501 | 413 CONTENT_TOO_LARGE | File exceeds maximum allowed size |
| 502 | 415 UNSUPPORTED_MEDIA_TYPE | File type is not supported |
| 504 | 403 FORBIDDEN | File ownership error |
| 505 | 403 FORBIDDEN | Participant check failed |
| 510 | 400 BAD_REQUEST | Validation error |
| 599 | 500 INTERNAL_SERVER_ERROR | Unexpected error |

### Upload Permission Rules

| Role/Side | Upload | Access (list/confirm) |
|-----------|--------|----------------------|
| CREATOR | ✅ | ✅ |
| MODERATOR | ✅ | ✅ |
| ACCEPTED + not OBSERVER | ✅ | ✅ |
| ACCEPTED + OBSERVER | ❌ | ✅ |
| Other | ❌ | ❌ |

### File Cleanup Schedulers

| Scheduler | Interval | Cleanup |
|-----------|----------|---------|
| cleanupExpiredPendingFiles | 5 min (configurable) | PENDING + expired → S3 delete + mark FAILED |
| cleanupFailedFiles | 10 min (configurable) | FAILED → S3 delete + soft delete |
| cleanupOldOutboxEvents | 24h | Outbox events older than 7 days → delete |

### S3 Key Structure

| Type | Object Key Pattern |
|------|--------------------|
| Debate file | `debates/{debateId}/files/{uuid}.{ext}` |
| Profile picture | `{userId}/{uuid}.{ext}` |

### Cross-Service Communication

| Direction | Protocol | Endpoint | Purpose |
|-----------|----------|----------|---------|
| file-service → debate-service | REST (sync) | `GET /internal/debates/{debateId}/participants/{userId}` | Participant check (side, role, status) |
| file-service → Kafka | Async (Debezium CDC) | `file.events` topic | File uploaded/deleted events |
| user-service → Kafka | Async (Debezium CDC) | `user.events` topic | User hard-delete events → file-service cleanup |

### S3Properties Configuration

```yaml
file:
  storage:
    endpoint: ${STORAGE_ENDPOINT:http://localhost:9000}
    presign-endpoint: ${STORAGE_PRESIGN_ENDPOINT:}
    access-key: ${STORAGE_ACCESS_KEY:minioadmin}
    secret-key: ${STORAGE_SECRET_KEY:minioadmin}
    debate-bucket: ${STORAGE_DEBATE_BUCKET:debate-files}
    profiles-bucket: ${STORAGE_PROFILES_BUCKET:profile-pictures}
    region: ${STORAGE_REGION:us-east-1}
    path-style-access: ${STORAGE_PATH_STYLE:true}
    auto-create-buckets: ${STORAGE_AUTO_CREATE:true}
  upload:
    max-file-size-bytes: ${STORAGE_MAX_FILE_SIZE:52428800}
    presign:
      upload-expiry-seconds: 300
      download-expiry-seconds: 3600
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

**117 test** — 0 failure

### Mevcut Testler

| Kategori | Sınıf | Test Sayısı | Kapsam |
|----------|-------|-------------|--------|
| Unit | FileValidatorTest | 21 | Extension, MIME, size validation, profile picture restrictions |
| Unit | DebateFileServiceTest | 18 | Upload URL, confirm, delete, list, participant check |
| Unit | ProfilePictureServiceTest | 13 | Upload URL, confirm + cleanup, delete, ownership |
| Unit | FileCleanupServiceTest | 15 | Pending/failed cleanup, user cleanup, other profile cleanup, S3 delete outside TX |
| Unit | UserEventConsumerTest | 2 | UserDeleted event handling, unknown event |
| Unit | BusinessErrorCodesTest | 9 | Error code enum verification |
| Unit | DebateFileMapperTest | 8 | MapStruct mapping verification |
| Unit | ProfilePictureMapperTest | 5 | MapStruct mapping verification |
| Integration | FileControllerIT | 14 | All debate file endpoints, real MinIO round-trip |
| Integration | ProfilePictureControllerIT | 13 | All profile picture endpoints, real MinIO round-trip |

### Test Altyapısı

| Dosya | Açıklama |
|-------|----------|
| `application-test.yml` | Testcontainers PG + MinIO config |
| `PostgresTestContainer` | Singleton PG container |
| `MinioTestContainer` | GenericContainer with `minio/minio:latest` |
| `BaseIT` | Base integration test class |
| `TestKafkaConfig` | NoOp KafkaTemplate |

---

## 7. Güncel Sorunlar ve Buglar

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | Debezium connector hardcoded `admin/1234` credentials — prod'da dedicated replication user gerekli | MEDIUM |
| 2 | MinIO presigned PUT Content-Type enforcement test edilmedi — R2 geçişinde doğrulanmalı | LOW |
