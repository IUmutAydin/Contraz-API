# Dosya Endpoint'leri

Dosya yükleme ve profil resmi yönetimi. Presigned URL pattern. Toplam 7 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.
> Dosya host: `media.contraz.app` (S3 presigned URL'ler)

---

## 3 Adımlı Yükleme Flow'u

```
1. Client → POST /files/debates          → Presigned upload URL al
2. Client → PUT (S3 presigned URL)       → Dosyayı S3'e yükle
3. Client → POST /files/debates/{id}/confirm → Yüklemeyi onayla
```

> Aynı pattern profil resimleri için de geçerli.

---

## Dosya Kısıtlamaları

### Tartışma Dosyaları

| Kural | Değer |
|-------|-------|
| Maks boyut | 50 MB (52 428 800 bayt) |
| Desteklenen türler | PDF, PNG, JPEG, GIF, WebP, CSV, DOCX, PPTX |
| Upload URL geçerliliği | 5 dakika |
| Download URL geçerliliği | 15 dakika (900 saniye) |

### Profil Resimleri

| Kural | Değer |
|-------|-------|
| Maks boyut | 50 MB (52 428 800 bayt) |
| Desteklenen türler | PNG, JPEG, GIF, WebP |
| Upload URL geçerliliği | 5 dakika |
| Download URL geçerliliği | 15 dakika (900 saniye) |

---

## FileStatus Lifecycle

```
PENDING ──confirm──▶ COMPLETED
   │
   ├──cleanup (5dk)──▶ FAILED
   └──delete─────────▶ DELETED
```

---

## DebateFileResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `id` | int | Dosya metadata ID |
| `debateId` | int | Tartışma ID |
| `userId` | int | Yükleyen kullanıcı ID |
| `originalName` | string | Orijinal dosya adı |
| `objectKey` | string | S3 obje anahtarı |
| `contentType` | string | MIME türü |
| `sizeBytes` | long | Dosya boyutu (bayt) |
| `status` | string | FileStatus (`PENDING`, `COMPLETED`, `FAILED`, `DELETED`) |
| `downloadUrl` | string? | Presigned indirme URL'si (confirm sonrası) |
| `uploadUrl` | string? | Presigned yükleme URL'si (sadece PENDING) |
| `createdAt` | string | Oluşturulma zamanı (ISO 8601) |

---

## ProfilePictureResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `id` | int | Profil resmi ID |
| `userId` | int | Sahip kullanıcı ID |
| `originalName` | string | Orijinal dosya adı |
| `contentType` | string | MIME türü |
| `sizeBytes` | long | Dosya boyutu (bayt) |
| `status` | string | FileStatus |
| `downloadUrl` | string? | Presigned indirme URL'si |
| `uploadUrl` | string? | Presigned yükleme URL'si |
| `createdAt` | string | Oluşturulma zamanı (ISO 8601) |

---

## POST /files/debates

**Auth:** ✅ Bearer (ACCEPTED katılımcı, OBSERVER hariç)
**Açıklama:** Tartışma dosyası için presigned upload URL oluştur. Katılımcı doğrulaması yapılır.

**Request:**

```json
{
  "debateId": 1,
  "fileName": "ai-ethics-research.pdf",
  "contentType": "application/pdf",
  "sizeBytes": 1048576
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `debateId` | int | ✅ | Tartışma ID |
| `fileName` | string | ✅ | Dosya adı (uzantı dahil), maks 30 karakter |
| `contentType` | string | ✅ | MIME türü |
| `sizeBytes` | long | ✅ | Pozitif tam sayı, maks 52 428 800 |

**Response:** `201 Created` → DebateFileResponse

```json
{
  "id": 1,
  "debateId": 1,
  "userId": 1,
  "originalName": "ai-ethics-research.pdf",
  "objectKey": "debates/1/files/a1b2c3d4-e5f6-7890.pdf",
  "contentType": "application/pdf",
  "sizeBytes": 1048576,
  "status": "PENDING",
  "downloadUrl": null,
  "uploadUrl": "https://media.contraz.app/debate-files/debates/1/files/a1b2c3d4-e5f6-7890.pdf?X-Amz-Signature=...",
  "createdAt": "2026-06-10T14:30:00Z"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/files/debates \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"debateId":1,"fileName":"ai-ethics-research.pdf","contentType":"application/pdf","sizeBytes":1048576}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 501 | 413 | Dosya boyutu sınırı aşıyor |
| 502 | 415 | Dosya türü desteklenmiyor |
| 505 | 403 | Katılımcı doğrulaması başarısız |

---

## POST /files/debates/{fileId}/confirm

**Auth:** ✅ Bearer (dosya sahibi)
**Açıklama:** Tartışma dosyası yüklemesini onayla. S3 HEAD isteği ile dosya varlığı doğrulanır.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `fileId` | int | ✅ Dosya ID |

**Response:** `200 OK` → DebateFileResponse

```json
{
  "id": 1,
  "debateId": 1,
  "userId": 1,
  "originalName": "ai-ethics-research.pdf",
  "objectKey": "debates/1/files/a1b2c3d4-e5f6-7890.pdf",
  "contentType": "application/pdf",
  "sizeBytes": 1048576,
  "status": "COMPLETED",
  "downloadUrl": "https://media.contraz.app/debate-files/debates/1/files/a1b2c3d4-e5f6-7890.pdf?X-Amz-Signature=...",
  "uploadUrl": null,
  "createdAt": "2026-06-10T14:30:00Z"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/files/debates/1/confirm \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 500 | 404 | Dosya bulunamadı |
| 504 | 403 | Dosya sahibi değilsiniz |

---

## GET /files/debates/debate/{debateId}

**Auth:** ✅ Bearer (ACCEPTED katılımcı)
**Açıklama:** Tartışmanın tamamlanmış dosyalarını listele.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `debateId` | int | ✅ Debate ID |

**Response:** `200 OK` → `DebateFileResponse[]`

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/files/debates/debate/1" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## DELETE /files/debates/{fileId}

**Auth:** ✅ Bearer (dosya sahibi)
**Açıklama:** Tartışma dosyasını sil (soft delete). Outbox ile file deleted event publish edilir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `fileId` | int | ✅ Dosya ID |

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/files/debates/1 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 500 | 404 | Dosya bulunamadı |
| 504 | 403 | Dosya sahibi değilsiniz |

---

## POST /files/profile-pictures

**Auth:** ✅ Bearer
**Açıklama:** Profil resmi için presigned upload URL oluştur.

**Request:**

```json
{
  "fileName": "profile-photo.jpg",
  "contentType": "image/jpeg",
  "sizeBytes": 524288
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `fileName` | string | ✅ | Dosya adı (uzantı dahil), maks 30 karakter |
| `contentType` | string | ✅ | Sadece image/* (PNG, JPEG, GIF, WebP) |
| `sizeBytes` | long | ✅ | Pozitif tam sayı, maks 52 428 800 |

**Response:** `201 Created` → ProfilePictureResponse

```json
{
  "id": 1,
  "userId": 1,
  "originalName": "profile-photo.jpg",
  "contentType": "image/jpeg",
  "sizeBytes": 524288,
  "status": "PENDING",
  "downloadUrl": null,
  "uploadUrl": "https://media.contraz.app/profile-pictures/1/a1b2c3d4-e5f6.jpg?X-Amz-Signature=...",
  "createdAt": "2026-06-10T14:30:00Z"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/files/profile-pictures \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"fileName":"profile-photo.jpg","contentType":"image/jpeg","sizeBytes":524288}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 501 | 413 | Dosya boyutu sınırı aşıyor |
| 502 | 415 | Dosya türü desteklenmiyor (sadece resim) |

---

## POST /files/profile-pictures/{fileId}/confirm

**Auth:** ✅ Bearer (dosya sahibi)
**Açıklama:** Profil resmi yüklemesini onayla. S3 HEAD doğrulaması yapılır. Onay sonrası eski profil resimleri temizlenir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `fileId` | int | ✅ Dosya ID |

**Response:** `200 OK` → ProfilePictureResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/files/profile-pictures/1/confirm \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 500 | 404 | Dosya bulunamadı |
| 504 | 403 | Dosya sahibi değilsiniz |

---

## DELETE /files/profile-pictures/{fileId}

**Auth:** ✅ Bearer (dosya sahibi)
**Açıklama:** Profil resmini sil (soft delete). Profil resmi outbox event publish etmez.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `fileId` | int | ✅ Dosya ID |

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/files/profile-pictures/1 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 500 | 404 | Dosya bulunamadı |
| 504 | 403 | Dosya sahibi değilsiniz |

---

## Upload İzin Matrisi

| Rol/Taraf | Upload | Listeleme |
|-----------|--------|-----------|
| CREATOR | ✅ | ✅ |
| MODERATOR | ✅ | ✅ |
| ACCEPTED (FOR/AGAINST) | ✅ | ✅ |
| ACCEPTED (OBSERVER) | ❌ | ✅ |
| Diğer | ❌ | ❌ |

---

## Özet Tablosu

| # | Method | Path | Yetki | Response |
|---|--------|------|-------|----------|
| 1 | POST | `/files/debates` | ACCEPTED (non-OBSERVER) | 201 DebateFileResponse |
| 2 | POST | `/files/debates/{fileId}/confirm` | Dosya sahibi | 200 DebateFileResponse |
| 3 | GET | `/files/debates/debate/{debateId}` | ACCEPTED | 200 DebateFileResponse[] |
| 4 | DELETE | `/files/debates/{fileId}` | Dosya sahibi | 204 |
| 5 | POST | `/files/profile-pictures` | Bearer | 201 ProfilePictureResponse |
| 6 | POST | `/files/profile-pictures/{fileId}/confirm` | Dosya sahibi | 200 ProfilePictureResponse |
| 7 | DELETE | `/files/profile-pictures/{fileId}` | Dosya sahibi | 204 |

---

## İlgili Dokümanlar

- [Hata Yönetimi](03-error-handling.md) — File-service hata kodları (500-599)
- [WebSocket](13-websocket.md) — FILE_UPLOADED, FILE_DELETED event'leri
- [İş Kuralları](14-business-rules.md) — Dosya boyutu ve tür kısıtlamaları
