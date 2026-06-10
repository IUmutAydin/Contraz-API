# Oylama Endpoint'leri

Tartışma oylama işlemleri. Toplam 4 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.

---

## Oylama Kuralları

| Kural | Detay |
|-------|-------|
| Kim oy verebilir | Sadece `side=OBSERVER` ve `status=ACCEPTED` katılımcılar |
| Oy değiştirme | ❌ Bir kez verilen oy değiştirilemez |
| Tekrar oy verme | ❌ Kullanıcı başına tartışma başına 1 oy (UNIQUE constraint) |
| Oylama durumu | `CLOSED` → (creator açar) → `OPEN` → (creator kapatır) → `CLOSED` |
| Tartışma tamamlandığında | `COMPLETED` (sonuç kesinleşir) |

---

## VoteStatus Lifecycle

```
CLOSED (varsayılan) ──open──▶ OPEN ──close──▶ CLOSED ──complete──▶ COMPLETED
```

---

## POST /debates/{id}/vote

**Auth:** ✅ Bearer (OBSERVER + ACCEPTED)
**Açıklama:** Tartışmada oy kullan. Sadece gözlemci ve kabul edilmiş katılımcılar oy verebilir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Request:**

```json
{
  "side": "FOR"
}
```

| Alan | Tür | Zorunlu | Açıklama |
|------|-----|---------|----------|
| `side` | string | ✅ | `FOR` veya `AGAINST` |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/vote \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456" \
  -H "Content-Type: application/json" \
  -d '{"side":"FOR"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 415 | 403 | Sadece gözlemciler oy verebilir |
| 418 | 403 | Oylama açık değil |
| — | 500 | Zaten oy verilmiş (UNIQUE constraint) |

---

## POST /debates/{id}/vote/open

**Auth:** ✅ Bearer (Creator veya Moderator)
**Açıklama:** Oylama dönemini aç. Sadece oluşturucu veya moderatör yapabilir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/vote/open \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 409 | 403 | Creator veya moderator değilsiniz |
| — | 409 | Oylama zaten açık |

---

## POST /debates/{id}/vote/close

**Auth:** ✅ Bearer (Creator veya Moderator)
**Açıklama:** Oylama dönemini kapat. Sadece oluşturucu veya moderatör yapabilir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/vote/close \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 409 | 403 | Creator veya moderator değilsiniz |
| — | 409 | Oylama zaten kapalı |

---

## GET /debates/{id}/votes

**Auth:** ✅ Bearer
**Açıklama:** Tartışmanın oylama sonuçlarını getir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Response:** `200 OK`

```json
{
  "forVotes": 14,
  "againstVotes": 10,
  "totalVotes": 24,
  "voteStatus": "OPEN"
}
```

| Alan | Tür | Açıklama |
|------|-----|----------|
| `forVotes` | long | FOR oyları |
| `againstVotes` | long | AGAINST oyları |
| `totalVotes` | long | Toplam oy |
| `voteStatus` | string | Oylama durumu (`OPEN`, `CLOSED`, `COMPLETED`) |

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates/1/votes" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## Özet Tablosu

| # | Method | Path | Yetki | Response |
|---|--------|------|-------|----------|
| 1 | POST | `/{id}/vote` | OBSERVER + ACCEPTED | 200 |
| 2 | POST | `/{id}/vote/open` | Creator/Moderator | 200 |
| 3 | POST | `/{id}/vote/close` | Creator/Moderator | 200 |
| 4 | GET | `/{id}/votes` | Bearer | 200 VoteCountResponse |

---

## İlgili Dokümanlar

- [Debate Endpoint'leri](06-endpoints-debate.md) — Tartışma CRUD ve session
- [Participant Endpoint'leri](07-endpoints-participants.md) — Katılımcı yönetimi ve taraf atama
- [Hata Yönetimi](03-error-handling.md) — Oylama hata kodları (415, 418)
- [WebSocket](13-websocket.md) — VOTE_CAST, VOTE_OPENED, VOTE_CLOSED event'leri
