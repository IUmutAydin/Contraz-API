# Contraz API — Genel Bakış

Mimari, domain yapısı, auth modeli ve genel kurallar.

---

## Mimari

```
┌──────────┐     ┌─────────────┐     ┌──────────────┐     ┌───────────────────┐
│  Client   │────▶│ Cloudflare  │────▶│  API Gateway │────▶│  user-service     │ :8081
│ (Flutter) │     │   (CDN)     │     │   :8080      │     │  debate-service   │ :8088
└──────────┘     └─────────────┘     │              │     │  file-service     │ :8082
                                     │  JWT validate │     └───────────────────┘
                                     │  Header enrich│
                                     │  Rate limit   │
                                     │  Routing      │
                                     └──────────────┘
```

### Gateway Flow

1. Client `Authorization: Bearer <JWT>` gönderir
2. Gateway JWT'yi doğrular
3. Downstream servislere header'ları ekler:
   - `X-User-Id` — kullanıcı ID
   - `X-User-Email` — email adresi
   - `X-User-Roles` — yetkiler (ROLE_USER, ROLE_ADMIN)
   - `X-Gateway-Secret` — gateway-secret (doğrulama amaçlı)
4. Downstream servisler JWT'ye doğrudan erişmez, sadece header'ları okur

---

## Domain Yapısı

| Domain | Amaç | Protokol |
|--------|-------|----------|
| `api.contraz.app` | REST API + WebSocket (STOMP) | HTTPS / WSS |
| `media.contraz.app` | Dosya yükleme/indirme (presigned URL) | HTTPS |

> `media.contraz.app` S3 presigned URL'lerin host'u olarak kullanılır. API istekleri dahil değildir.

---

## Servisler

| Servis | Port | Sorumluluk | Veritabanı |
|--------|------|------------|------------|
| config-server | 8888 | Merkezi konfigürasyon | Yok |
| eureka-server | 8761 | Service discovery | Yok |
| api-gateway | 8080 | JWT validation, routing, rate limit | Yok |
| user-service | 8081 | Auth, user CRUD, profil, email | PostgreSQL |
| debate-service | 8088 | Tartışma, participant, vote, chat, argument, reaction | PG + MongoDB + Redis |
| file-service | 8082 | Dosya yükleme/indirme (S3 presigned) | PostgreSQL + S3 |

---

## API Versiyonlama

Tüm endpoint'ler `/api/v1` prefix'i ile başlar:

```
https://api.contraz.app/api/v1/auth/register
https://api.contraz.app/api/v1/debates
https://api.contraz.app/api/v1/user/me
```

---

## İstek Formatı

| Header | Değer |
|--------|-------|
| `Content-Type` | `application/json` |
| `Authorization` | `Bearer <JWT>` (auth gerektiren endpoint'ler) |

---

## Rate Limit

| Route | Limit | Açıklama |
|-------|-------|----------|
| `/api/v1/auth/**` | 10 istek/dk | Kayıt, giriş, aktivasyon |
| `/api/v1/user/**` | 120 istek/dk | User CRUD, profil |
| `/api/v1/debates/**` | 60 istek/dk | Tartışma işlemleri |
| `/api/v1/presence/**` | 30 istek/dk | Heartbeat, online |
| `/api/v1/files/**` | 30 istek/dk | Dosya yükleme |
| `/ws/**` | 30 istek/dk | WebSocket bağlantı |

**429 Too Many Requests** durumunda `Retry-After` header'ı döner.

---

## Swagger

> **PRODUCTION'DA KAPALI.** Bu dokümanları referans al.

---

## Sayfalama (Pageable)

Liste endpoint'leri Spring `Pageable` kullanır:

| Param | Varsayılan | Açıklama |
|-------|-----------|----------|
| `page` | `0` | Sayfa numarası (0-indexed) |
| `size` | `20` | Sayfa başına öğe |
| `sort` | Servise özel | `field,direction` (örn: `createdAt,desc`) |

**Response:** Standart Spring `Page` formatı:

```json
{
  "content": [...],
  "pageable": { "pageNumber": 0, "pageSize": 20 },
  "totalElements": 42,
  "totalPages": 3,
  "last": false,
  "first": true
}
```

---

## İlgili Dokümanlar

- [Quick Start](00-quick-start.md) — 5 dakikada başla
- [Kimlik Doğrulama](02-authentication.md) — JWT, token lifecycle
- [Hata Yönetimi](03-error-handling.md) — Error format, HTTP kodları, business kodları
- [Auth Endpoint'leri](04-endpoints-auth.md) — Kayıt, giriş, token yönetimi
- [User Endpoint'leri](05-endpoints-user.md) — Hesap ve profil yönetimi
- [Debate Endpoint'leri](06-endpoints-debate.md) — Tartışma CRUD ve session
- [Participant Endpoint'leri](07-endpoints-participants.md) — Katılımcı yönetimi
