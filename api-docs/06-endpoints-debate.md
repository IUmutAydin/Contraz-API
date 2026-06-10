# Debate Endpoint'leri

Tartışma CRUD (7) + Session (3) + Tags (1) = 11 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir (aksi belirtilmedikçe).

---

## Enum Değerleri

### DebateStatus

| Değer | Açıklama |
|-------|----------|
| `DRAFT` | Taslak |
| `SCHEDULED` | Planlanmış |
| `LIVE` | Canlı (aktif oturum) |
| `COMPLETED` | Tamamlanmış |
| `CANCELLED` | İptal edilmiş |
| `DEPLETED` | Tüm moderator/creator ayrıldı |

### DebateFormat

| Değer | Açıklama |
|-------|----------|
| `ONE_VS_ONE` | 1'e 1 |
| `TEAM` | Takım |
| `FREE_FOR_ALL` | Serbest |

### DebateVisibility

| Değer | Açıklama |
|-------|----------|
| `PUBLIC` | Herkes katılabilir |
| `INVITE_ONLY` | Sadece davetliler |

---

## Gömülü Nesneler

### CreatorInfo

| Alan | Tür | Açıklama |
|------|-----|----------|
| `userId` | int | Oluşturucunun kullanıcı ID'si |
| `firstName` | string | Ad |
| `lastName` | string | Soyad |
| `userName` | string | Kullanıcı adı |
| `profilePictureId` | string? | Profil resmi dosya ID |

### Outcome

| Alan | Tür | Açıklama |
|------|-----|----------|
| `winningSide` | string? | Kazanan taraf (`FOR` / `AGAINST`) |
| `resultType` | string? | Sonuç türü (`MAJORITY_VOTE`) |
| `totalVotesCast` | int | Toplam oy sayısı |
| `forVotes` | int | FOR oyları |
| `againstVotes` | int | AGAINST oyları |
| `decidedAt` | string? | Karar zamanı (ISO-8601) |

---

## POST /debates

**Auth:** ✅ Bearer
**Açıklama:** Yeni tartışma oluştur. Giriş yapmış kullanıcı creator olur.

**Request:**

```json
{
  "settings": {
    "title": "Yapay Zeka ve Etik",
    "description": "Yapay zekanın etik sınırları üzerine bir tartışma",
    "format": "ONE_VS_ONE",
    "visibility": "PUBLIC",
    "language": "tr",
    "maxParticipants": 10,
    "scheduledAt": "2026-07-01T18:00:00Z",
    "durationMinutes": 60,
    "rules": "Kişisel saldırı yasak; iddialar için kaynak göster",
    "tags": ["teknoloji", "etik"]
  }
}
```

### Settings Alanları

| Alan | Tür | Zorunlu | Varsayılan | Açıklama |
|------|-----|---------|-----------|----------|
| `title` | string | ✅ | — | Max 100 karakter |
| `description` | string? | ❌ | — | Açıklama |
| `format` | DebateFormat | ✅ | — | Tartışma formatı |
| `visibility` | DebateVisibility? | ❌ | `PUBLIC` | Görünürlük |
| `language` | string? | ❌ | `en` | ISO 639-1 dil kodu |
| `maxParticipants` | int? | ❌ | — | Maks katılımcı |
| `scheduledAt` | string? | ❌ | — | Planlanan başlangıç (ISO-8601) |
| `durationMinutes` | int? | ❌ | — | Süre (dakika) |
| `rules` | string? | ❌ | — | Özel kurallar |
| `tags` | string[]? | ❌ | — | Mevcut tag listesi |

> **Önemli:** Tag'ler SADECE mevcut tag'lerden seçilebilir. Yeni tag oluşturulamaz. Geçersiz tag → `414 TAG_NOT_FOUND`.

**Response:** `200 OK` → [DebateDetailResponse](#debatedetailresponse)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "settings": {
      "title": "Yapay Zeka ve Etik",
      "description": "Yapay zekanın etik sınırları üzerine bir tartışma",
      "format": "ONE_VS_ONE",
      "visibility": "PUBLIC",
      "language": "tr",
      "maxParticipants": 10,
      "scheduledAt": "2026-07-01T18:00:00Z",
      "durationMinutes": 60,
      "tags": ["teknoloji", "etik"]
    }
  }'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| — | 400 | Validasyon hatası |
| 412 | 403 | Yetkisiz |
| 414 | 404 | Tag bulunamadı |

---

## GET /debates

**Auth:** ✅ Bearer
**Açıklama:** Sayfalanmış ve filtrelenebilir tartışma listesi.

**Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `status` | DebateStatus? | ❌ | Durum filtresi |
| `visibility` | DebateVisibility? | ❌ | Görünürlük filtresi |
| `format` | DebateFormat? | ❌ | Format filtresi |
| `tags` | string[]? | ❌ | Tag filtresi (virgülle) |
| `search` | string? | ❌ | Başlık/açıklama arama |
| `page` | int | ❌ | Sayfa (0-indexed) |
| `size` | int | ❌ | Sayfa boyutu |
| `sort` | string | ❌ | `field,direction` |

**Sort Alanları:** `createdAt`, `scheduledAt`, `startedAt`, `title`, `debateId`
**Varsayılan Sort:** `createdAt,desc`

**Response:** `200 OK` → `Page<DebateListResponse>`

### DebateListResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `debateId` | int | Tartışma ID |
| `title` | string | Başlık |
| `status` | string | Durum |
| `format` | string | Format |
| `visibility` | string | Görünürlük |
| `tags` | string[] | Tag'ler |
| `creator` | CreatorInfo | Oluşturucu bilgisi |
| `createdAt` | string | Oluşturulma zamanı |
| `participantCount` | int | Katılımcı sayısı |

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates?status=SCHEDULED&page=0&size=10&sort=createdAt,desc" \
  -H "Authorization: Bearer <TOKEN>"
```

---

## GET /debates/{id}

**Auth:** ✅ Bearer
**Açıklama:** Tartışma detayı. Katılımcılar, oylar ve oturum bilgisi dahil.

**Response:** `200 OK` → DebateDetailResponse

### DebateDetailResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `id` | int | Tartışma ID |
| `title` | string | Başlık |
| `description` | string? | Açıklama |
| `status` | string | Durum |
| `format` | string | Format |
| `visibility` | string | Görünürlük |
| `language` | string | Dil kodu |
| `maxParticipants` | int? | Maks katılımcı |
| `scheduledAt` | string? | Planlanan başlangıç |
| `startedAt` | string? | Gerçek başlangıç |
| `endedAt` | string? | Bitiş zamanı |
| `durationMinutes` | int? | Süre (dakika) |
| `rules` | string? | Kurallar |
| `tags` | string[] | Tag'ler |
| `creator` | CreatorInfo | Oluşturucu |
| `createdAt` | string | Oluşturulma |
| `updatedAt` | string | Güncellenme |
| `participantCount` | int | Katılımcı sayısı |
| `outcome` | Outcome? | Sonuç (tamamlanmışsa) |

**curl:**

```bash
curl -s -w "\n%{http_code}" https://api.contraz.app/api/v1/debates/1 \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |

---

## PUT /debates/{id}

**Auth:** ✅ Bearer
**Açıklama:** Tartışmanın tam güncellemesi. Sadece creator yapabilir.

**Request:**

```json
{
  "settings": {
    "title": "Yapay Zeka ve Etik (Güncellendi)",
    "description": "Güncellenmiş açıklama",
    "format": "FREE_FOR_ALL",
    "visibility": "PUBLIC",
    "language": "tr",
    "maxParticipants": 20,
    "scheduledAt": "2026-07-01T19:00:00Z",
    "durationMinutes": 90,
    "rules": "Yeni kurallar",
    "tags": ["teknoloji", "etik", "felsefe"]
  }
}
```

> PUT'ta `visibility`, `format`, `language` alanları zorunlu (null olamaz).

**Response:** `200 OK` → DebateDetailResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PUT https://api.contraz.app/api/v1/debates/1 \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{
    "settings": {
      "title": "Yapay Zeka ve Etik (Güncellendi)",
      "description": "Güncellenmiş açıklama",
      "format": "FREE_FOR_ALL",
      "visibility": "PUBLIC",
      "language": "tr",
      "maxParticipants": 20,
      "durationMinutes": 90,
      "tags": ["teknoloji", "etik"]
    }
  }'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 412 | 403 | Creator değilsiniz |
| 414 | 404 | Tag bulunamadı |

---

## PATCH /debates/{id}

**Auth:** ✅ Bearer
**Açıklama:** Tartışmanın kısmi güncellemesi. Sadece creator yapabilir. Gönderilen alanlar güncellenir.

**Request:**

```json
{
  "settings": {
    "title": "Yapay Zeka ve Etik — 2. Oturum",
    "maxParticipants": 15
  }
}
```

> Tüm settings alanları opsiyonel. Null olanlar değiştirilmez.

**Response:** `200 OK` → DebateDetailResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PATCH https://api.contraz.app/api/v1/debates/1 \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"settings":{"title":"Yapay Zeka ve Etik — 2. Oturum","maxParticipants":15}}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 412 | 403 | Creator değilsiniz |
| 414 | 404 | Tag bulunamadı |

---

## DELETE /debates/{id}

**Auth:** ✅ Bearer
**Açıklama:** Tartışmayı sil (soft delete). Sadece creator yapabilir.

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/debates/1 \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 412 | 403 | Creator değilsiniz |

---

## GET /debates/live

**Auth:** ✅ Bearer
**Açıklama:** Canlı (LIVE durumundaki) tartışmaları listeler. Redis cache'den okunur, çok hızlı.

**Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `format` | DebateFormat? | ❌ | Format filtresi |
| `visibility` | DebateVisibility? | ❌ | Görünürlük filtresi |
| `tags` | string[]? | ❌ | Tag filtresi |
| `search` | string? | ❌ | Başlık/açıklama arama |

**Response:** `200 OK` → `List<DebateListResponse>` (sayfalama yok)

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates/live" \
  -H "Authorization: Bearer <TOKEN>"
```

---

## GET /debates/tags

**Auth:** ✅ Bearer
**Açıklama:** Tüm mevcut tag'leri kullanım sayısıyla listeler.

**Response:** `200 OK`

```json
[
  { "name": "etik", "debateCount": 8 },
  { "name": "felsefe", "debateCount": 5 },
  { "name": "teknoloji", "debateCount": 12 }
]
```

| Alan | Tür | Açıklama |
|------|-----|----------|
| `name` | string | Tag adı |
| `debateCount` | long | Bu tag'i kullanan tartışma sayısı |

**curl:**

```bash
curl -s -w "\n%{http_code}" https://api.contraz.app/api/v1/debates/tags \
  -H "Authorization: Bearer <TOKEN>"
```

---

## Session Endpoint'leri

### POST /debates/{id}/start

**Auth:** ✅ Bearer
**Açıklama:** Tartışmayı başlat. `SCHEDULED` → `LIVE`. Sadece creator.

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/start \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 411 | 400 | Geçersiz durum geçişi |
| 412 | 403 | Creator değilsiniz |

---

### POST /debates/{id}/end

**Auth:** ✅ Bearer
**Açıklama:** Tartışmayı bitir. `LIVE` → `COMPLETED`. Sadece creator.

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/end \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 401 | 403 | Tartışma canlı değil |
| 411 | 400 | Geçersiz durum geçişi |
| 412 | 403 | Creator değilsiniz |

---

### POST /debates/{id}/cancel

**Auth:** ✅ Bearer
**Açıklama:** Tartışmayı iptal et. Tamamlanmamış tartışmalar iptal edilebilir. Sadece creator.

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/cancel \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 411 | 400 | Geçersiz durum geçişi |
| 412 | 403 | Creator değilsiniz |

---

## Status Geçiş Diyagramı

```
DRAFT ──→ SCHEDULED ──→ LIVE ──→ COMPLETED
               │          │
               └──→ CANCELLED   DEPLETED
                         │
                         └──→ CANCELLED
```

> `DEPLETED`: Tüm moderator ve creator oturumdan ayrıldığında otomatik tetiklenir.

---

## Özet Tablosu

| # | Method | Path | Açıklama |
|---|--------|------|----------|
| 1 | POST | `/debates` | Tartışma oluştur |
| 2 | GET | `/debates` | Liste (sayfalanmış) |
| 3 | GET | `/debates/{id}` | Detay |
| 4 | PUT | `/debates/{id}` | Tam güncelleme |
| 5 | PATCH | `/debates/{id}` | Kısmi güncelleme |
| 6 | DELETE | `/debates/{id}` | Sil |
| 7 | GET | `/debates/live` | Canlı tartışmalar |
| 8 | GET | `/debates/tags` | Tag listesi |
| 9 | POST | `/debates/{id}/start` | Başlat |
| 10 | POST | `/debates/{id}/end` | Bitir |
| 11 | POST | `/debates/{id}/cancel` | İptal et |

---

## İlgili Dokümanlar

- [Participant Endpoint'leri](07-endpoints-participants.md) — Katılımcı yönetimi
- [Hata Yönetimi](03-error-handling.md) — debate-service hata kodları
- [Genel Bakış](01-overview.md) — Mimari ve genel yapı
