# Chat Endpoint'leri

Tartışma sohbet mesajları. Cursor-based sayfalama. Toplam 4 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.

---

## ChatMessageResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `messageId` | string | Benzersiz mesaj ID (MongoDB ObjectId) |
| `user` | UserInfo | Gönderen kullanıcı bilgisi |
| `content` | string | Mesaj içeriği (silinmişse boş) |
| `replyTo` | string? | Yanıtlanan mesaj ID |
| `createdAt` | string | Oluşturulma zamanı (ISO 8601) |
| `editedAt` | string? | Düzenlenme zamanı |
| `deleted` | boolean | Soft delete durumu |

### Gömülü Nesne: UserInfo

| Alan | Tür | Açıklama |
|------|-----|----------|
| `userId` | int | Kullanıcı ID |
| `firstName` | string | Ad |
| `lastName` | string | Soyad |
| `userName` | string | Kullanıcı adı |
| `profilePictureId` | string? | Profil resmi dosya ID |

---

## ChatPageResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `messages` | ChatMessageResponse[] | Mesaj listesi |
| `hasOlder` | boolean | Daha eski mesaj var mı |
| `hasNewer` | boolean | Daha yeni mesaj var mı |

---

## Cursor-Based Sayfalama

Chat mesajları MongoDB ObjectId tabanlı cursor ile sayfalanır:

| Param | Tür | Varsayılan | Açıklama |
|-------|-----|-----------|----------|
| `cursor` | string? | — | Sayfalama cursor'u (mesaj ObjectId) |
| `direction` | string | `BEFORE` | `BEFORE` (eski mesajlar) veya `AFTER` (yeni mesajlar) |
| `limit` | int | `20` | Getirilecek mesaj sayısı |

> İlk yükleme: `cursor` olmadan çağr → en yeni mesajlar. Eski mesajlar: son mesajın `messageId` değerini `cursor` olarak gönder.

---

## GET /debates/{id}/chat

**Auth:** ✅ Bearer
**Açıklama:** Tartışmanın sohbet mesajlarını cursor-based sayfalama ile getir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Query Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `cursor` | string? | ❌ | Mesaj ObjectId |
| `direction` | string | ❌ | `BEFORE` veya `AFTER` (varsayılan: `BEFORE`) |
| `limit` | int | ❌ | Mesaj sayısı (varsayılan: `20`) |

**Response:** `200 OK` → ChatPageResponse

```json
{
  "messages": [
    {
      "messageId": "6651a2b3c4d5e6f7a8b9c0d2",
      "user": {
        "userId": 2,
        "firstName": "Ayşe",
        "lastName": "Demir",
        "userName": "ayse_demir",
        "profilePictureId": null
      },
      "content": "Karşı tarafın argümanı geçerli ama yeterli değil.",
      "replyTo": null,
      "createdAt": "2026-06-10T14:30:00Z",
      "editedAt": null,
      "deleted": false
    }
  ],
  "hasOlder": true,
  "hasNewer": false
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates/1/chat?limit=20" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## POST /debates/{id}/chat

**Auth:** ✅ Bearer (ACCEPTED katılımcı)
**Açıklama:** Sohbet mesajı gönder. Kabul edilmiş katılımcı olmanız gerekir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Request:**

```json
{
  "content": "Bu konuda farklı bir perspektif sunmak isterim.",
  "replyTo": "6651a2b3c4d5e6f7a8b9c0d2"
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `content` | string | ✅ | Maks 2000 karakter |
| `replyTo` | string? | ❌ | Yanıtlanan mesaj ID |

**Response:** `200 OK` → ChatMessageResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/chat \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"content":"Bu konuda farklı bir perspektif sunmak isterim."}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 403 | 403 | Kabul edilmiş katılımcı değilsiniz |

---

## PUT /debates/{id}/chat/{msgId}

**Auth:** ✅ Bearer (mesaj sahibi)
**Açıklama:** Kendi mesajınızı düzenle. Sadece mesaj sahibi düzenleyebilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `msgId` | string | ✅ | Mesaj ID (MongoDB ObjectId) |

**Request:**

```json
{
  "content": "Bu konuda farklı bir perspektif sunmak isterim (düzenlenmiş)."
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `content` | string | ✅ | Maks 2000 karakter |

**Response:** `200 OK` → ChatMessageResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PUT https://api.contraz.app/api/v1/debates/1/chat/6651a2b3c4d5e6f7a8b9c0d2 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"content":"Bu konuda farklı bir perspektif sunmak isterim (düzenlenmiş)."}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya mesaj bulunamadı |
| 405 | 403 | Sadece kendi mesajınızı düzenleyebilirsiniz |

---

## DELETE /debates/{id}/chat/{msgId}

**Auth:** ✅ Bearer (mesaj sahibi veya moderator)
**Açıklama:** Mesajı sil. Mesaj sahibi veya moderator silebilir. **Soft delete** — içerik boşaltılır, `deleted=true` olur.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `msgId` | string | ✅ | Mesaj ID (MongoDB ObjectId) |

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/debates/1/chat/6651a2b3c4d5e6f7a8b9c0d2 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya mesaj bulunamadı |
| 405 | 403 | Mesaj sahibi veya moderator değilsiniz |

---

## Özet Tablosu

| # | Method | Path | Yetki | Response |
|---|--------|------|-------|----------|
| 1 | GET | `/{id}/chat` | Bearer | 200 ChatPageResponse |
| 2 | POST | `/{id}/chat` | ACCEPTED | 200 ChatMessageResponse |
| 3 | PUT | `/{id}/chat/{msgId}` | Mesaj sahibi | 200 ChatMessageResponse |
| 4 | DELETE | `/{id}/chat/{msgId}` | Sahip/Moderator | 204 |

---

## İlgili Dokümanlar

- [Argüman Endpoint'leri](10-endpoints-arguments.md) — Argüman ve tepki işlemleri
- [Hata Yönetimi](03-error-handling.md) — Chat hata kodları (405, 407)
- [WebSocket](13-websocket.md) — CHAT_MESSAGE_SENT, CHAT_MESSAGE_EDITED, CHAT_MESSAGE_DELETED event'leri
- [İş Kuralları](14-business-rules.md) — Soft delete kuralları
