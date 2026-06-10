# Contraz API — Quick Start

5 dakikada ilk API isteğini at.

## Ön Koşullar

- `curl` yüklü olmalı

---

## Adım 1 — Kayıt Ol

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "firstName": "Ahmet",
    "lastName": "Yılmaz",
    "userName": "ahmet_yilmaz",
    "birthDate": "1995-06-15",
    "email": "ahmet@example.com",
    "password": "Test1234!"
  }'
```

**Beklenen:** `202` (boş body, aktivasyon kodu email'e gönderildi)

---

## Adım 2 — Hesabı Aktifleştir

Email'e gelen 6 haneli kodu kullan:

```bash
curl -s -w "\n%{http_code}" -X GET "https://api.contraz.app/api/v1/auth/activate-account?token=482917&email=ahmet@example.com"
```

**Beklenen:** `200` (boş body)

---

## Adım 3 — Giriş Yap (Token Al)

```bash
curl -s -X POST https://api.contraz.app/api/v1/auth/authenticate \
  -H "Content-Type: application/json" \
  -d '{
    "email": "ahmet@example.com",
    "password": "Test1234!"
  }'
```

**Beklenen:**

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456",
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

> `token` değerini kopyala. Aşağıdaki adımlarda `<TOKEN>` yerine yapıştır.

---

## Adım 4 — Tartışmaları Listele

```bash
curl -s -w "\n%{http_code}" -X GET "https://api.contraz.app/api/v1/debates?page=0&size=10" \
  -H "Authorization: Bearer <TOKEN>"
```

**Beklenen:** `200` + sayfalanmış tartışma listesi

---

## Adım 5 — Canlı Tartışmaları Gör

```bash
curl -s -X GET "https://api.contraz.app/api/v1/debates/live" \
  -H "Authorization: Bearer <TOKEN>"
```

**Beklenen:** `200` + aktif canlı tartışmalar

---

## Adım 6 — Mevcut Tag'leri Gör

```bash
curl -s -X GET "https://api.contraz.app/api/v1/debates/tags" \
  -H "Authorization: Bearer <TOKEN>"
```

**Beklenen:**

```json
[
  { "name": "teknoloji", "debateCount": 12 },
  { "name": "etik", "debateCount": 8 }
]
```

---

## Özet

| Adım | Endpoint | Auth |
|------|----------|------|
| Kayıt | `POST /auth/register` | ❌ Public |
| Aktivasyon | `GET /auth/activate-account` | ❌ Public |
| Giriş | `POST /auth/authenticate` | ❌ Public |
| Tartışma Listesi | `GET /debates` | ✅ Bearer |
| Canlı Tartışmalar | `GET /debates/live` | ✅ Bearer |
| Tag'ler | `GET /debates/tags` | ✅ Bearer |

## Sonraki Adım

→ [Genel Bakış](01-overview.md) — Mimari, domain yapısı ve auth modeli
