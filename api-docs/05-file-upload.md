# Profil Resmi ve Club Banner Yükleme

file-service, profil resmi ve Club banner dosyalarını presigned URL üzerinden yönetir. Debate dosya zinciri bu kapsamda değildir.

## Ortak akış

1. Client upload endpoint'inden presigned S3 upload URL alır.
2. Client dosyayı doğrudan S3-compatible storage'a yükler.
3. Client confirm endpoint'ini çağırır.
4. file-service S3 `HEAD` ile nesneyi doğrular, metadata'yı `COMPLETED` yapar ve ilgili outbox event'ini kaydeder.
5. Debezium CDC event'i ilgili topic'e taşır.

Upload URL 5 dakika, download URL 15 dakika geçerlidir. Varsayılan maksimum dosya boyutu 5 MB'tır ve config ile değiştirilebilir. Desteklenen image MIME türleri PNG, JPEG, GIF ve WebP'dir.

## Profil resmi

| Method | Endpoint | Açıklama |
|--------|----------|----------|
| POST | `/files/profile-pictures` | Presigned upload URL oluşturur |
| POST | `/files/profile-pictures/{fileId}/confirm` | S3 nesnesini doğrular ve profile picture event'i üretir |

Profil dosyasının confirm edilmesiyle eski profile picture cleanup edilir. `ProfilePictureUploadedEvent`, `profile-picture.events` topic'ine gider; user-service event'i tüketerek `UserProfile.profilePictureId` alanını public CDN URL'i ile günceller. Bu güncelleme user-service'in `ProfileUpdatedEvent` akışıyla debate-service'e yayılır. Client `PUT /user/me/profile` ile `profilePictureId` gönderemez.

```text
client -> file-service confirm
       -> profile-picture.events
       -> user-service UserProfile güncellemesi
       -> user.events / ProfileUpdatedEvent
       -> debate-service user projection ve cache güncellemesi
```

## Club banner

| Method | Endpoint | Açıklama |
|--------|----------|----------|
| POST | `/files/clubs/{clubId}/banner` | Club creator veya accepted moderator için presigned upload URL oluşturur |
| POST | `/files/clubs/{clubId}/banner/{fileId}/confirm` | Banner nesnesini doğrular, tamamlar ve event üretir |

Banner metadata'sı profile picture metadata'sından ayrı `club_banner_metadata` tablosunda tutulur. `clubId` cross-service FK değildir. Object key biçimi `clubs/{clubId}/{uuid}.{extension}` şeklindedir.

```text
presigned upload URL
    -> client doğrudan storage'a yükler
    -> confirm + S3 HEAD
    -> ClubBannerMetadata COMPLETED + outbox
    -> club-banner.events
    -> user-service Club.bannerRef güncellemesi
```

Club banner ve profile picture cleanup işlemleri tek `FileCleanupScheduler` tarafından yürütülür. User hard-delete event'i profile picture kayıtlarını, ClubDeleted event'i ise club access kayıtlarını ve banner dosyalarını temizler.

## Event ve consumer matrisi

| Event | Producer | Topic | Consumer | Payload |
|-------|----------|-------|----------|---------|
| `ProfilePictureUploadedEvent` | file-service | `profile-picture.events` | user-service (`user-file-profile-sync`) | `userId`, `profilePictureUrl`, `objectKey` |
| `ClubBannerUploadedEvent` | file-service | `club-banner.events` | user-service (`user-file-club-sync`) | `clubId`, `fileId`, `bannerUrl`, `objectKey` |

Producer akışı `OutboxHelper.saveOutbox(aggregateId, aggregateType, eventType, payload)` ile tek genel method kullanır. `profile-picture` ve `club-banner` aggregate type değerleri Debezium EventRouter tarafından aynı isimli topic'lere route edilir. Consumer hatalarında standart 3 retry, 2 saniye backoff ve DLT akışı kullanılır.

## Dosya yaşam döngüsü

```text
PENDING -> COMPLETED
        -> FAILED  (süre aşımı veya cleanup)
        -> DELETED (silme/soft delete)
```

## Error code'lar

Detay: [`07-error-codes.md`](07-error-codes.md)

| Endpoint | Error Codes |
|----------|-------------|
| POST `/files/profile-pictures` | `501 FILE_TOO_LARGE`, `502 UNSUPPORTED_FILE_TYPE`, `506 VALIDATION_ERROR` |
| POST `/files/profile-pictures/{fileId}/confirm` | `500 FILE_NOT_FOUND`, `503 FILE_ACCESS_DENIED`, `505 FILE_STATE_INVALID` |
| POST `/files/clubs/{clubId}/banner` | `501 FILE_TOO_LARGE`, `502 UNSUPPORTED_FILE_TYPE`, `504 CLUB_ACCESS_DENIED`, `506 VALIDATION_ERROR` |
| POST `/files/clubs/{clubId}/banner/{fileId}/confirm` | `500 FILE_NOT_FOUND`, `503 FILE_ACCESS_DENIED`, `504 CLUB_ACCESS_DENIED`, `505 FILE_STATE_INVALID` |

Swagger: **Profile Pictures** ve **Club Banner** tag'leri.
