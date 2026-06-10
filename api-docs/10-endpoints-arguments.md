# Argüman ve Tepki Endpoint'leri

Argüman yönetimi ve tepki (reaction) işlemleri. Toplam 8 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.

---

## ReactionType Enum

| Değer | Açıklama |
|-------|----------|
| `FIRE` | 🔥 Ateşli |
| `HEART` | ❤️ Kalp |
| `THUMBS_UP` | 👍 Beğeni |
| `THUMBS_DOWN` | 👎 Beğenmeme |
| `CLAP` | 👏 Alkış |
| `LAUGH` | 😂 Kahkaha |
| `THINKING` | 🤔 Düşünceli |

---

## ArgumentResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `argumentId` | string | Benzersiz argüman ID (MongoDB ObjectId) |
| `participantId` | int | Katılımcı kayıt ID |
| `user` | UserInfo | Yazar kullanıcı bilgisi |
| `side` | string | Taraf (FOR/AGAINST/OBSERVER) |
| `content` | string | Argüman içeriği |
| `replyTo` | string? | Yanıtlanan argüman ID |
| `createdAt` | string | Oluşturulma zamanı (ISO 8601) |
| `updatedAt` | string? | Güncellenme zamanı |
| `reactionCounts` | object | Tepki sayıları (`{"FIRE":5,"CLAP":3}`) |

---

## ArgumentPageResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `arguments` | ArgumentResponse[] | Argüman listesi |
| `hasOlder` | boolean | Daha eski argüman var mı |
| `hasNewer` | boolean | Daha yeni argüman var mı |

---

## ReactionResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `argumentId` | string | Argüman ID |
| `user` | UserInfo | Tepki veren kullanıcı |
| `type` | string | Tepki türü |
| `createdAt` | string | Oluşturulma zamanı (ISO 8601) |

---

## Cursor-Based Sayfalama (Argümanlar)

Argümanlar MongoDB ObjectId tabanlı cursor ile sayfalanır:

| Param | Tür | Varsayılan | Açıklama |
|-------|-----|-----------|----------|
| `cursor` | string? | — | Sayfalama cursor'u (argüman ObjectId) |
| `direction` | string | `BEFORE` | `BEFORE` (eski) veya `AFTER` (yeni) |
| `limit` | int | `20` | Getirilecek argüman sayısı |

---

## GET /debates/{id}/arguments

**Auth:** ✅ Bearer
**Açıklama:** Tartışmanın argümanlarını cursor-based sayfalama ile getir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Query Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `cursor` | string? | ❌ | Argüman ObjectId |
| `direction` | string | ❌ | `BEFORE` veya `AFTER` (varsayılan: `BEFORE`) |
| `limit` | int | ❌ | Argüman sayısı (varsayılan: `20`) |

**Response:** `200 OK` → ArgumentPageResponse

```json
{
  "arguments": [
    {
      "argumentId": "6651a2b3c4d5e6f7a8b9c0d1",
      "participantId": 3,
      "user": {
        "userId": 1,
        "firstName": "Ahmet",
        "lastName": "Yılmaz",
        "userName": "ahmet_yilmaz",
        "profilePictureId": null
      },
      "side": "FOR",
      "content": "Yapay zeka etik kararlarında şeffaflık kritik bir gerekliliktir.",
      "replyTo": null,
      "createdAt": "2026-06-10T14:30:00Z",
      "updatedAt": null,
      "reactionCounts": {
        "FIRE": 3,
        "CLAP": 2
      }
    }
  ],
  "hasOlder": true,
  "hasNewer": false
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates/1/arguments?limit=20" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## POST /debates/{id}/argument

**Auth:** ✅ Bearer (ACCEPTED katılımcı, OBSERVER hariç)
**Açıklama:** Yeni argüman oluştur. Kabul edilmiş ve gözlemci olmayan katılımcı olmanız gerekir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Request:**

```json
{
  "content": "Yapay zeka etik kararlarında şeffaflık kritik bir gerekliliktir.",
  "replyTo": "6651a2b3c4d5e6f7a8b9c0d1"
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `content` | string | ✅ | Maks 5000 karakter |
| `replyTo` | string? | ❌ | Yanıtlanan argüman ID |

**Response:** `200 OK` → ArgumentResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/argument \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"content":"Yapay zeka etik kararlarında şeffaflık kritik bir gerekliliktir."}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 404 | 403 | Gözlemciler argüman yazamaz |

---

## PUT /debates/{id}/argument/{argId}

**Auth:** ✅ Bearer (argüman sahibi)
**Açıklama:** Kendi argümanınızı düzenle. Sadece argüman sahibi düzenleyebilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `argId` | string | ✅ | Argüman ID (MongoDB ObjectId) |

**Request:**

```json
{
  "content": "Yapay zeka etik kararlarında şeffaflık ve hesap verilebilirlik kritik gerekliliklerdir."
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `content` | string | ✅ | Maks 5000 karakter |

**Response:** `200 OK` → ArgumentResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PUT https://api.contraz.app/api/v1/debates/1/argument/6651a2b3c4d5e6f7a8b9c0d1 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"content":"Yapay zeka etik kararlarında şeffaflık ve hesap verilebilirlik kritik gerekliliklerdir."}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya argüman bulunamadı |
| 405 | 403 | Sadece kendi argümanınızı düzenleyebilirsiniz |
| 406 | 404 | Argüman bulunamadı |

---

## DELETE /debates/{id}/argument/{argId}

**Auth:** ✅ Bearer (argüman sahibi veya moderator)
**Açıklama:** Argümanı sil. Argüman sahibi veya moderator silebilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `argId` | string | ✅ | Argüman ID (MongoDB ObjectId) |

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/debates/1/argument/6651a2b3c4d5e6f7a8b9c0d1 \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya argüman bulunamadı |
| 405 | 403 | Argüman sahibi veya moderator değilsiniz |
| 406 | 404 | Argüman bulunamadı |

---

## GET /debates/{id}/argument/{argId}/reactions

**Auth:** ✅ Bearer
**Açıklama:** Bir argümanın tüm tepkilerini listele. MongoDB'den okunur.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `argId` | string | ✅ | Argüman ID |

**Response:** `200 OK` → `ReactionResponse[]`

```json
[
  {
    "argumentId": "6651a2b3c4d5e6f7a8b9c0d1",
    "user": {
      "userId": 2,
      "firstName": "Ayşe",
      "lastName": "Demir",
      "userName": "ayse_demir",
      "profilePictureId": null
    },
    "type": "FIRE",
    "createdAt": "2026-06-10T14:35:00Z"
  }
]
```

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates/1/argument/6651a2b3c4d5e6f7a8b9c0d1/reactions" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## POST /debates/{id}/argument/{argId}/react

**Auth:** ✅ Bearer (ACCEPTED katılımcı)
**Açıklama:** Argümana tepki ekle. **Redis-first** yazılır, 5 saniyede bir MongoDB'e flush edilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `argId` | string | ✅ | Argüman ID |

**Request:**

```json
{
  "type": "FIRE"
}
```

| Alan | Tür | Zorunlu | Açıklama |
|------|-----|---------|----------|
| `type` | ReactionType | ✅ | Tepki türü |

**Response:** `200 OK` → ReactionResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/argument/6651a2b3c4d5e6f7a8b9c0d1/react \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"type":"FIRE"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya argüman bulunamadı |
| 416 | 400 | Bu argümana zaten tepki verdiniz |

---

## PUT /debates/{id}/argument/{argId}/react

**Auth:** ✅ Bearer (tepki sahibi)
**Açıklama:** Mevcut tepkinizi değiştir. **Redis-first** yazılır.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `argId` | string | ✅ | Argüman ID |

**Request:**

```json
{
  "type": "CLAP"
}
```

**Response:** `200 OK` → ReactionResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PUT https://api.contraz.app/api/v1/debates/1/argument/6651a2b3c4d5e6f7a8b9c0d1/react \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"type":"CLAP"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma, argüman veya tepki bulunamadı |
| 417 | 404 | Tepki bulunamadı |

---

## DELETE /debates/{id}/argument/{argId}/react

**Auth:** ✅ Bearer (tepki sahibi)
**Açıklama:** Tepkinizi kaldır. **Redis-first** silinir, 5 saniyede bir MongoDB'e flush edilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `argId` | string | ✅ | Argüman ID |

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/debates/1/argument/6651a2b3c4d5e6f7a8b9c0d1/react \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma, argüman veya tepki bulunamadı |
| 417 | 404 | Tepki bulunamadı |

---

## Özet Tablosu

| # | Method | Path | Yetki | Response |
|---|--------|------|-------|----------|
| 1 | GET | `/{id}/arguments` | Bearer | 200 ArgumentPageResponse |
| 2 | POST | `/{id}/argument` | ACCEPTED (non-OBSERVER) | 200 ArgumentResponse |
| 3 | PUT | `/{id}/argument/{argId}` | Argüman sahibi | 200 ArgumentResponse |
| 4 | DELETE | `/{id}/argument/{argId}` | Sahip/Moderator | 204 |
| 5 | GET | `/{id}/argument/{argId}/reactions` | Bearer | 200 ReactionResponse[] |
| 6 | POST | `/{id}/argument/{argId}/react` | ACCEPTED | 200 ReactionResponse |
| 7 | PUT | `/{id}/argument/{argId}/react` | Tepki sahibi | 200 ReactionResponse |
| 8 | DELETE | `/{id}/argument/{argId}/react` | Tepki sahibi | 204 |

---

## İlgili Dokümanlar

- [Chat Endpoint'leri](09-endpoints-chat.md) — Sohbet mesajları
- [Hata Yönetimi](03-error-handling.md) — Argüman/tepki hata kodları (404-418)
- [WebSocket](13-websocket.md) — ARGUMENT_ADDED, ARGUMENT_UPDATED, ARGUMENT_DELETED, REACTION_UPDATED event'leri
- [İş Kuralları](14-business-rules.md) — Redis-first tepki pattern'i
