---
name: s3-presigned-upload
description: Implement or modify file-service S3-compatible upload flows — presign, direct client upload, confirm, validation, PG metadata, cleanup, and profile-picture/club-banner event delivery to user-service. Use for any file upload or storage path change.
---

# S3 Presigned Upload

## Scope
file-service only — identical shape for profile pictures and club banners. This is the
rule 27 context: **no inter-service REST**; user/service integration happens purely via
Kafka events. Verified anchors:

- `file-service/src/main/java/com/founder/fileservice/service/S3Service.java`
- `file-service/.../service/profile/ProfilePictureService.java`
- `file-service/.../service/club/ClubBannerService.java` (+ `ClubAccessService` authorization)
- `file-service/.../service/FileValidator.java`, `FilePersistenceHelper.java`,
  `FileCleanupService.java`
- `controller/profile/ProfilePictureController.java`,
  `controller/club/ClubBannerController.java`
- `config/S3Config.java` (`S3Client` + `S3Presigner`, dynamic path-style, separate
  presign endpoint), `S3BucketInitializer.java` (dev-only bucket auto-create)
- `properties/S3Properties.java` — `@ConfigurationProperties(prefix = "file")`

## Flow (verified execution order)

1. **Presign**
   `POST /files/profile-pictures` or `POST /files/clubs/{clubId}/banner`:
   - `FileValidator.preValidateProfilePicture(preValidate for banner)` — extension,
     MIME compatibility, size checks (see below);
   - `FilePersistenceHelper.saveNew*Metadata` inside `@Transactional` → row in
     `profile_picture_metadata` / `club_banner_metadata`, status `PENDING`,
     `expiresAt` set;
   - `S3Service.generatePresignedUploadUrl(objectKey, contentType, contentLength)`
     **outside the transaction** (`presignPutObject` with contentType, contentLength,
     cacheControl);
   - response record: `{id, uploadUrl, cacheControl}`.
2. **Client upload** — the client PUTs the bytes straight to S3/MinIO/R2 with the
   presigned URL. The service never proxies or stores bytes.
3. **Confirm**
   `POST /files/profile-pictures/{fileId}/confirm` (or
   `POST /files/clubs/{clubId}/banner/{fileId}/confirm`):
   - `S3Service.headObject` existence check — **outside TX**
     (`NoSuchKeyException` → `FILE_NOT_FOUND(500)`);
   - `confirmPendingAndPublish` in one `@Transactional`: status `PENDING → COMPLETED`
     **and** outbox event save (see `outbox-sync` skill);
   - `S3Service.generateDownloadUrl(objectKey, updatedAt)` — public CDN URL with
     `?v=<updatedAt>` cache-buster, outside TX;
   - re-confirm on COMPLETED is idempotent (returns the URL again);
     non-PENDING/COMPLETED state → `FILE_STATE_INVALID(504)`.
   - ownership: metadata userId/club rules enforced before anything
     (`FILE_ACCESS_FORBIDDEN(503)`; banner confirm additionally via
     `ClubAccessService` against the local `ClubMembershipAccess` projection).

## FileValidator

- Image-only content types `image/png|jpeg|gif|webp`; extensions
  `png|jpg|jpeg|gif|webp`; extension↔MIME compatibility map — mismatch →
  `UNSUPPORTED_FILE_TYPE(502)`.
- Size cap `file.upload.max-file-size-bytes` (default `5242880` = **5 MB**) →
  `FILE_TOO_LARGE(501)`.
- Codes come from `exception/handler/BusinessErrorCodes.java` (file band 500s — see
  `exception-handler` skill).

## Object keys and URLs

| Type | Key format | Note |
|------|-----------|------|
| Profile picture | `users/{userId}/profile-picture` | stable key per user; newer upload shadows the old object (`ProfilePictureService` builds `"users/" + userId + "/profile-picture"`) |
| Club banner | `clubs/{clubId}/banner` | stable key per club; newer upload shadows the old object (`ClubBannerService` builds `"clubs/" + clubId + "/banner"`) |

- Downloads are **public CDN URLs** built from `STORAGE_PROFILES_PUBLIC_URL`
  (`S3Service.generateDownloadUrl` — no presigning for reads; `v=` is derived from
  `updatedAt` for cache busting).
- Presign upload expiry `file.upload.presign.upload-expiry-seconds` — default **300s**;
  download expiry 900s; `S3Properties` keeps cleanup/presign/storage knobs
  (`STORAGE_ENDPOINT|PRESIGN_ENDPOINT|ACCESS_KEY|SECRET_KEY|PROFILES_BUCKET|REGION|PATH_STYLE|AUTO_CREATE`).

## Events → user-service bridge

| Event | Record fields | Route + consumer effect |
|-------|---------------|--------------------------|
| Confirm picture | `event/profile/ProfilePictureUploadedEvent(userId, profilePictureUrl)` | topic `profile-picture.events` → user-service `kafka/consumer/profile/ProfilePictureEventConsumer.java` (group **`user-file-profile-sync`**) sets `UserProfile.profilePictureId = URL` and republishes `ProfileUpdatedEvent` toward debate-service |
| Confirm banner | `event/club/ClubBannerUploadedEvent(clubId, fileId, bannerUrl, objectKey)` | topic `club-banner.events` → user-service `kafka/consumer/club/ClubBannerEventConsumer.java` (group `user-file-club-sync`) updates `Club.bannerRef` |
| Delete picture | `event/profile/ProfilePictureDeletedEvent(userId)` | cleanup signaling |

Outbox is mandatory: confirm + `kafka/outbox/OutboxHelper.saveOutbox` in the same TX;
`scheduler/OutboxCleanupScheduler` purges processed rows (7-day retention).

## Transaction discipline (file-service-specific rules)

- **`@Lazy` self-injection forbidden** — every in-transaction DB mutation lives in
  `service/FilePersistenceHelper.java`; the entity services orchestrate around it.
- **No `PESSIMISTIC_WRITE`** — concurrency guards are the status machine + application
  idempotency checks (`if status == COMPLETED return existing URL`, else confirm).
- Status lifecycle: `PENDING → COMPLETED` (confirm) | `PENDING → FAILED` (expiry cleanup) |
  `DELETED` (logical delete after S3 removal).
- Cleanup: `FileCleanupScheduler` — expired PENDING (≥5 min) and FAILED (≥10 min)
  batches are S3-deleted then marked through `FileCleanupService` (per-item TX,
  S3 calls outside TX).

## Rules

1. TX separation is structural, not advisory: any new flow keeps DB writes in
   `FilePersistenceHelper` and S3 IO outside TX.
2. Local metadata is the only PG state; object data has a single key convention per
   type (above) — never invent new key shapes without extending this skill.
3. Add tests in pairs: `FileValidatorTest` unit cases for every rejection +
   `ProfilePictureControllerIT` / `ClubBannerControllerIT` against the real
   `MinioTestContainer` round-trip (event assertions with Awaitility) — see
   `test-pattern` skill; run `scripts/dev.sh test file-service`.

## Anchor index (exact paths, `file-service/src/main/java/com/founder/fileservice/`)

| Item | Path |
|------|------|
| S3 IO | `<a>/service/S3Service.java` — `generatePresignedUploadUrl`, `headObject`, `deleteFile`, `generateDownloadUrl(objectKey, updatedAt)` |
| Flows | `<a>/service/profile/ProfilePictureService.java`, `<a>/service/club/ClubBannerService.java`, `<a>/service/club/ClubAccessService.java` |
| Validation | `<a>/service/FileValidator.java`, `service/FileCleanupService.java`, `service/FilePersistenceHelper.java` |
| Controllers | `<a>/controller/profile/ProfilePictureController.java`, `<a>/controller/club/ClubBannerController.java` |
| Entities | `<a>/entity/profile/ProfilePictureMetadata.java`, `entity/club/ClubBannerMetadata.java`, `entity/club/ClubMembershipAccess.java`, `entity/FileStatus.java` |
| Events | `<a>/event/profile/ProfilePictureUploadedEvent.java`, `ProfilePictureDeletedEvent.java`; `event/club/ClubBannerUploadedEvent.java` |
| Outbox | `<a>/kafka/outbox/OutboxHelper.java`, `<a>/scheduler/OutboxCleanupScheduler.java` |
| Storage config | `<a>/config/S3Config.java`, `<a>/config/S3BucketInitializer.java`, `<a>/properties/S3Properties.java` |
| Cleanup | `<a>/scheduler/FileCleanupScheduler.java` |
| Errors | `<a>/exception/handler/BusinessErrorCodes.java` (file band), `exception/error/file/`, `exception/error/club/` |
| Migrations | `file-service/src/main/resources/db/migration/V1__profile_picture_metadata.sql`, `V2__club_banner_and_access.sql`, `V3__outbox.sql` |
| Tests | `file-service/src/test/java/com/founder/fileservice/` — unit `service/FileValidatorTest.java` + `integration` `ProfilePictureControllerIT`, `ClubBannerControllerIT` |

Endpoint surface (transcribed): `POST /files/profile-pictures`,
`POST /files/profile-pictures/{fileId}/confirm`, `DELETE /files/profile-pictures`,
`POST /files/clubs/{clubId}/banner`, `POST /files/clubs/{clubId}/banner/{fileId}/confirm`
(confirm the exact controller list before new routes — the AGENTS table may lag behind).

## Common failure modes (reject in review)

- Calling S3 (presign/HEAD/delete) inside a `@Transactional` boundary — all external
  storage IO sits outside TX; DB work is isolated in `FilePersistenceHelper` (file-service
  rule: no `@Lazy` self-injection).
- Proxying object bytes through the service or adding binary columns — presigned PUT and
  public CDN download URLs are the only transfer paths.
- Inventing new object-key shapes without extending the fixed conventions
  (`users/{userId}/profile-picture`, `clubs/{clubId}/banner`).
- Confirming without the `headObject` existence check or without state checks —
  `FILE_NOT_FOUND(500)` / `FILE_STATE_INVALID(504)` codes encode both branches.
- Banner confirmation without the `ClubAccessService` membership check.
- Skipping the outbox event at confirm time or publishing it in a separate transaction —
  confirm metadata flip + event row commit together (bridge to user-service relies on it).
- Replacing the image set in `FileValidator` ad-hoc per controller instead of the shared
  validator (image-only profile restriction lives in `preValidateProfilePicture`).
- Assuming MinIO enforces the presigned Content-Type — flagged untested in
  `file-service/AGENTS.md` (R2 transition checklist).
