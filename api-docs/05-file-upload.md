# Dosya Yükleme

## Akış
1. POST /files/... → presigned upload URL al
2. PUT <uploadUrl> → S3'e direkt yükle (client tarafı)
3. POST /files/.../{fileId}/confirm → onayla + download URL al

5 dk içinde confirm yapılmazsa dosya cleanup ile FAILED olur.

## Domain
| Domain | Kullanım |
|--------|----------|
| api.contraz.app | REST API |
| media.contraz.app | Upload/Download (S3 presigned) |

## Kısıtlar
| Kural | Değer |
|-------|-------|
| Max boyut | 50 MB |
| Türler (debate) | PDF, PNG, JPEG, GIF, WebP, CSV, DOCX, PPTX |
| Türler (profil) | PNG, JPEG, GIF, WebP |
| Dosya adı | Max 30 karakter |
| Upload URL | 5 dk |
| Download URL | 15 dk |
| Confirm penceresi | 5 dk |

## Profil Resmi
Aynı 3-adımlı akış. Client WebP'ye çevirmeli. Confirm'de eski profil resmi otomatik temizlenir.

## Upload İzni

| Role/Side | Upload | Erişim (list/confirm) |
|-----------|--------|----------------------|
| CREATOR | ✅ | ✅ |
| MODERATOR | ✅ | ✅ |
| ACCEPTED + not OBSERVER | ✅ | ✅ |
| ACCEPTED + OBSERVER | ❌ | ✅ |
| Diğer | ❌ | ❌ |

Profil resmi: Herkes kendi yükleyebilir. Delete: dosya sahibi.

## WS Event'leri

**Sadece debate dosyaları WS event yayınlar. Profil resmi işlemleri by design WS publish ETMEZ.**

Akış: file-service confirm/delete → outbox + Kafka (`file.events`) → debate-service consumer → `/topic/debate/{debateId}`.

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `FILE_UPLOADED` | POST /files/debates/{fileId}/confirm | FileUploadedEvent |
| `FILE_DELETED` | DELETE /files/debates/{fileId} | FileDeletedEvent |

FileUploadedEvent: `fileId`, `debateId`, `userId`, `originalName`, `objectKey`, `contentType`, `sizeBytes`
FileDeletedEvent: `fileId`, `debateId`, `userId`, `objectKey`

WS protokol detayı: `08-websocket.md`

## Error Code Numaraları

Açıklamalar: `07-error-codes.md`. Burada sadece numaralar + isim:

| Endpoint | Error Codes |
|----------|-------------|
| POST /files/debates | 501 FILE_TOO_LARGE, 502 UNSUPPORTED_FILE_TYPE, 505 PARTICIPANT_CHECK_FAILED |
| POST /files/debates/{fileId}/confirm | 500 FILE_NOT_FOUND, 504 FILE_OWNERSHIP_ERROR |
| GET /files/debates/debate/{debateId} | 500, 504, 505 |
| DELETE /files/debates/{fileId} | 500, 504 |
| POST /files/profile-pictures | 501, 502 |
| POST /files/profile-pictures/{fileId}/confirm | 500, 504 |
| DELETE /files/profile-pictures/{fileId} | 500, 504 |

Detay: Swagger → Files
