# Profil Resmi ve Club Banner Yükleme

file-service, profil resmi ve Club banner dosyalarını presigned URL üzerinden yönetir. Debate dosya zinciri bu kapsamda değildir.

## Ortak kurallar

- Upload URL 5 dakika geçerlidir.
- Download URL presigned değildir; `profiles-public-url` üzerinden oluşturulan public CDN URL'idir.
- Yeni metadata kayıtlarında object key sabittir: `users/{userId}/profile-picture` veya `clubs/{clubId}/banner`.
- Daha önce UUID formatında key kullanan legacy kayıtların mevcut object key'i korunur.
- Görsel değiştiğinde aynı metadata satırı ve object key yeniden kullanılır; S3 nesnesi aynı key üzerine yazılır.
- Confirm sonrası `updatedAt` değeriyle version'lanmış download URL üretilir. `v` query parametresi object key'in parçası değildir.
- Client kendi timestamp değerini üretmemeli; API veya user-service tarafından dönen download URL'i kullanmalıdır.
- Varsayılan maksimum dosya boyutu 5 MB'tır ve config ile değiştirilebilir. Desteklenen image MIME türleri PNG, JPEG, GIF ve WebP'dir.
- Profil resmi ve Club banner upload request'lerinde `fileName` boş olamaz ve en fazla 255 karakter olabilir; `contentType` boş olamaz ve en fazla 127 karakter olabilir. `sizeBytes` sıfırdan büyük olmalıdır.
- Upload formunda dosya seçildiğinde orijinal dosya adını 255 karakterle, gönderilen MIME türünü 127 karakterle sınırlayın. MIME türü desteklenen görsel biçimlerinden biri olmalıdır.

## Ortak akış

1. Client upload endpoint'inden presigned S3 upload URL alır.
2. Response içindeki `cacheControl` değeriyle dosyayı doğrudan S3-compatible storage'a yükler.
3. Client confirm endpoint'ini çağırır.
4. file-service S3 `HEAD` ile nesneyi doğrular, metadata'yı `COMPLETED` yapar ve ilgili outbox event'ini kaydeder.
5. Debezium CDC event'i ilgili topic'e taşır.

Upload response örneği:

```json
{
  "id": 42,
  "uploadUrl": "https://storage.example.com/users/3/profile-picture?X-Amz-Signature=...",
  "cacheControl": "public, max-age=31536000, immutable"
}
```

Client, presigned URL'e aşağıdaki header'larla PUT gönderir. `Content-Type` ve `Cache-Control` değerleri upload URL oluşturulurken imzalanan değerlerle aynı olmalıdır.

```http
PUT {uploadUrl}
Content-Type: image/webp
Content-Length: 123456
Cache-Control: public, max-age=31536000, immutable
```

## Profil resmi

| Method | Endpoint | Açıklama |
|--------|----------|----------|
| POST | `/files/profile-pictures` | Presigned upload URL oluşturur |
| POST | `/files/profile-pictures/{fileId}/confirm` | S3 nesnesini doğrular ve profile picture event'i üretir |
| DELETE | `/files/profile-pictures` | Kullanıcının profil resmini S3'ten siler ve profile picture alanını temizleyen event üretir |

Confirm response örneği:

```json
{
  "profilePictureUrl": "https://media.contraz.app/users/3/profile-picture?v=2026-08-31T10%3A30%3A00Z"
}
```

Profil resmi değiştirildiğinde yeni bir metadata satırı oluşturulmaz. Aynı kullanıcıya ait metadata satırı ve object key kullanılır. Confirm başarılı olduktan sonra `updatedAt` değişir ve yeni `v` değeriyle yeni download URL oluşur. Böylece path aynı kalırken browser/CDN eski version'ı yeni URL ile karıştırmaz.

`ProfilePictureUploadedEvent`, `profile-picture.events` topic'ine gider. user-service event'i tüketerek `UserProfile.profilePictureId` alanını public CDN URL'i ile günceller. Alan adı legacy olsa da değeri metadata ID değil, version query parametresi içeren download URL'dir. Bu güncelleme user-service'in `ProfileUpdatedEvent` akışıyla debate-service'e yayılır. Client `PUT /user/me/profile` ile `profilePictureId` gönderemez.

Profil resmi silindiğinde endpoint `204 No Content` döner, metadata soft-delete edilir ve `ProfilePictureDeletedEvent` üretilir. user-service bu event'i tüketerek `UserProfile.profilePictureId` alanını `null` yapar.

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
| DELETE | `/files/clubs/{clubId}/banner` | Club banner'ını S3'ten siler ve banner alanını temizleyen event üretir |

Banner metadata'sı profile picture metadata'sından ayrı `club_banner_metadata` tablosunda tutulur. `clubId` cross-service FK değildir. Yeni kayıtlar için object key biçimi `clubs/{clubId}/banner` şeklindedir; legacy UUID key'leri korunur.

Confirm response örneği:

```json
{
  "bannerUrl": "https://media.contraz.app/clubs/7/banner?v=2026-08-31T10%3A30%3A00Z"
}
```

Banner değiştirildiğinde aynı metadata satırı ve object key kullanılır. Confirm sonrası oluşan yeni `v` değerli URL user-service'teki `Club.bannerRef` alanına event bridge üzerinden yazılır. Silme endpoint'i `204 No Content` döner ve `ClubBannerDeletedEvent` sonrasında `bannerRef` `null` olur.

```text
presigned upload URL
    -> client doğrudan storage'a yükler
    -> confirm + S3 HEAD
    -> ClubBannerMetadata COMPLETED + outbox
    -> club-banner.events
    -> user-service Club.bannerRef güncellemesi
```

## Event ve consumer matrisi

| Event | Producer | Topic | Consumer | Payload |
|-------|----------|-------|----------|---------|
| `ProfilePictureUploadedEvent` | file-service | `profile-picture.events` | user-service (`user-file-profile-sync`) | `userId`, `profilePictureUrl` |
| `ProfilePictureDeletedEvent` | file-service | `profile-picture.events` | user-service (`user-file-profile-sync`) | `userId` |
| `ClubBannerUploadedEvent` | file-service | `club-banner.events` | user-service (`user-file-club-sync`) | `clubId`, `bannerUrl` |
| `ClubBannerDeletedEvent` | file-service | `club-banner.events` | user-service (`user-file-club-sync`) | `clubId` |

User-service'in URL senkronizasyonu için `fileId` ve `objectKey` event payload'ında taşınmaz; consumer yalnız ilgili public URL alanını günceller veya silme event'inde `null` yapar. Producer akışı `OutboxHelper.saveOutbox(aggregateId, aggregateType, eventType, payload)` ile tek genel method kullanır. `profile-picture` ve `club-banner` aggregate type değerleri Debezium EventRouter tarafından aynı isimli topic'lere route edilir. Consumer hatalarında standart 3 retry, 2 saniye backoff ve DLT akışı kullanılır.

## Dosya yaşam döngüsü

```text
PENDING -> COMPLETED
        -> FAILED  (süre aşımı veya cleanup)
        -> DELETED (silme/soft delete)
```

Replace işlemi yeni dosya yaşam döngüsünü aynı metadata satırı üzerinde başlatır. Delete işlemi object'i S3'ten kaldırır, metadata'yı soft-delete eder ve user-service'teki URL referansını temizler.

## Cleanup

Club banner ve profile picture cleanup işlemleri tek `FileCleanupScheduler` tarafından yürütülür:

- Süresi geçen `PENDING` kayıtlar S3'ten silinir ve `FAILED` yapılır.
- `FAILED` kayıtlar cleanup edilir ve metadata soft-delete edilir.
- User hard-delete event'i profile picture kayıtlarını, ClubDeleted event'i ise club banner kayıtlarını temizler.

## Error code'lar

Detay: [`01-error-codes.md`](01-error-codes.md)

| Endpoint | Error Codes |
|----------|-------------|
| POST `/files/profile-pictures` | `501 FILE_TOO_LARGE`, `502 UNSUPPORTED_FILE_TYPE`, `590 VALIDATION_ERROR` |
| POST `/files/profile-pictures/{fileId}/confirm` | `500 FILE_NOT_FOUND`, `503 FILE_ACCESS_FORBIDDEN`, `504 FILE_STATE_INVALID` |
| DELETE `/files/profile-pictures` | Domain error yok; aktif görsel yoksa da `204 No Content` döner |
| POST `/files/clubs/{clubId}/banner` | `501 FILE_TOO_LARGE`, `502 UNSUPPORTED_FILE_TYPE`, `510 CLUB_ACCESS_FORBIDDEN`, `590 VALIDATION_ERROR` |
| POST `/files/clubs/{clubId}/banner/{fileId}/confirm` | `500 FILE_NOT_FOUND`, `503 FILE_ACCESS_FORBIDDEN`, `510 CLUB_ACCESS_FORBIDDEN`, `504 FILE_STATE_INVALID` |
| DELETE `/files/clubs/{clubId}/banner` | `510 CLUB_ACCESS_FORBIDDEN` |

Swagger: **Profile Pictures** ve **Club Banner** tag'leri.
