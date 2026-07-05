# Profil Resmi Yükleme

> file-service **sadece profil resmi** yönetir. Debate dosya işlevselliği kaldırıldı.

## Akış

1. `POST /files/profile-pictures` → presigned upload URL al
2. `PUT <uploadUrl>` → S3'e direkt yükle (client tarafı)
3. `POST /files/profile-pictures/{fileId}/confirm` → onayla + download URL al

5 dk içinde confirm yapılmazsa dosya cleanup ile FAILED olur.

Confirm başarılı olunca file-service `ProfilePictureUploadedEvent` Kafka'ya publish eder → user-service consume eder → `UserProfile.profilePictureId` (artık URL) otomatik güncellenir → mevcut `ProfileUpdatedEvent` flow'u → debate-service'e yayılır. **Client'ın ayrıca `PUT /user/me/profile` çağırmasına gerek yoktur.**

```
client → POST /files/profile-pictures/{id}/confirm
        → file-service publishes ProfilePictureUploadedEvent
        → user-service consume → UserProfile.profilePictureId = URL
        → ProfileUpdatedEvent → debate-service (cache + MongoDB sync)
```

## Domain

| Domain | Kullanım |
|--------|----------|
| api.contraz.app | REST API |
| media.contraz.app | Upload/Download (S3 presigned) |

## Kısıtlar

| Kural | Değer |
|-------|-------|
| Max boyut | 50 MB |
| Türler (profil) | PNG, JPEG, GIF, WebP |
| Dosya adı | Max 30 karakter |
| Upload URL | 5 dk |
| Download URL | 15 dk |
| Confirm penceresi | 5 dk |

## Profil Resmi Otomatik Senkronizasyon

Confirm başarılı olduğunda, eski profil resmi otomatik temizlenir ve yeni URL `UserProfile.profilePictureId` alanına yazılır. Bu işlem **event-driven**'dır:

- Client `PUT /user/me/profile` ile `profilePictureId` set edemez (alan artık request'te yok)
- Profil resmi sadece file-service → Kafka → user-service bridge ile güncellenir
- `ProfileResponse.profilePictureId` read-only'dir ve public CDN URL'si içerir

## Event Bridge Detayı

| Event | Producer | Consumer | Payload |
|-------|----------|----------|---------|
| `ProfilePictureUploadedEvent` | file-service (outbox + Debezium CDC) | user-service (`user-service-pp-sync`) | `userId`, `profilePictureUrl`, `objectKey` |

Hata durumunda 3 retry (2s) → DLT.

> Profil resmi işlemleri WebSocket event publish ETMEZ — debate-service'e profil güncellemesi mevcut `ProfileUpdatedEvent` (user.events topic) üzerinden yayılır.

## Error Code Numaraları

Açıklamalar: `07-error-codes.md`. Burada sadece numaralar + isim:

| Endpoint | Error Codes |
|----------|-------------|
| POST /files/profile-pictures | 501 FILE_TOO_LARGE, 502 UNSUPPORTED_FILE_TYPE |
| POST /files/profile-pictures/{fileId}/confirm | 500 FILE_NOT_FOUND, 504 FILE_OWNERSHIP_ERROR |
| DELETE /files/profile-pictures/{fileId} | 500, 504 |

Detay: Swagger → Profile Pictures
