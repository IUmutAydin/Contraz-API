# Presence Endpoint'leri

Çevrimiçi kullanıcı varlığı. Toplam 1 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.

---

## Nasıl Çalışır

Presence tamamen otomatiktir — manuel endpoint yoktur:

| İşlem | Tetikleyici |
|-------|------------|
| Çevrimiçi ol | `/topic/debate/{id}` WebSocket SUBSCRIBE |
| Çevrimdışı ol | WebSocket UNSUBSCRIBE veya DISCONNECT |
| Veri kaynağı | Redis (60 saniye TTL heartbeat) |

> Detaylar için [WebSocket dokümanı](13-websocket.md).

---

## GET /presence/online

**Auth:** ✅ Bearer
**Açıklama:** Çevrimiçi kullanıcıların zenginleştirilmiş listesini getir. Kullanıcı profili ve bağlı olduğu tartışma bilgisi dahil.

**Response:** `200 OK` → `PresenceUserResponse[]`

```json
[
  {
    "userId": 1,
    "firstName": "Ahmet",
    "lastName": "Yılmaz",
    "userName": "ahmet_yilmaz",
    "profilePictureId": null,
    "debateId": 1,
    "debateTitle": "Yapay Zeka ve Etik"
  },
  {
    "userId": 2,
    "firstName": "Ayşe",
    "lastName": "Demir",
    "userName": "ayse_demir",
    "profilePictureId": null,
    "debateId": null,
    "debateTitle": null
  }
]
```

### PresenceUserResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `userId` | int | Kullanıcı ID |
| `firstName` | string | Ad |
| `lastName` | string | Soyad |
| `userName` | string | Kullanıcı adı |
| `profilePictureId` | string? | Profil resmi dosya ID |
| `debateId` | int? | Bağlı olduğu tartışma ID (yoksa null) |
| `debateTitle` | string? | Bağlı olduğu tartışma başlığı (yoksa null) |

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/presence/online" \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## Özet Tablosu

| # | Method | Path | Yetki | Response |
|---|--------|------|-------|----------|
| 1 | GET | `/presence/online` | Bearer | 200 PresenceUserResponse[] |

---

## İlgili Dokümanlar

- [WebSocket](13-websocket.md) — Presence tetikleyicileri (SUBSCRIBE/UNSUBSCRIBE)
- [Genel Bakış](01-overview.md) — Rate limit (30 istek/dk)
