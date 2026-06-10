# Kimlik Doğrulama (Authentication)

JWT yapısı, token lifecycle ve auth flow.

---

## Auth Flow

```
Register → Activate → Login → API İsteği (Bearer Token)
                                  │
                                  ├─ Token süresi doldu → Refresh → Yeni token çifti
                                  └─ Oturumu kapat → Logout → Refresh token iptal
```

---

## 1. Register (Kayıt)

**Endpoint:** `POST /api/v1/auth/register`
**Auth:** ❌ Public

```json
{
  "firstName": "Ahmet",
  "lastName": "Yılmaz",
  "userName": "ahmet_yilmaz",
  "birthDate": "1995-06-15",
  "email": "ahmet@example.com",
  "password": "Test1234!"
}
```

**Response:** `202 Accepted` (boş body)

Aktivasyon kodu email'e gönderilir. Giriş yapabilmek için önce aktivasyon gerekir.

### Kurallar

| Alan | Kural |
|------|-------|
| `firstName` | 2-50 karakter, zorunlu |
| `lastName` | 2-50 karakter, zorunlu |
| `userName` | 3-30 karakter, sadece `[a-zA-Z0-9_]`, zorunlu, unique |
| `birthDate` | Geçmiş tarih, zorunlu (format: `YYYY-MM-DD`) |
| `email` | Geçerli email, zorunlu, unique |
| `password` | 8-128 karakter; en az 1 büyük, 1 küçük, 1 rakam, 1 özel karakter |

### Özel Karakterler (password)

`! @ # $ % ^ & * ( ) _ + - = [ ] { } ; ' : " \ | , . < > / ?`

---

## 2. Hesap Aktivasyonu

**Endpoint:** `GET /api/v1/auth/activate-account?token={TOKEN}&email={EMAIL}`
**Auth:** ❌ Public

```
GET /api/v1/auth/activate-account?token=482917&email=ahmet@example.com
```

**Response:** `200 OK` (boş body)

- Token: 6 haneli numerik kod
- Geçerlilik: 10 dakika
- Tekrar gönder: `POST /api/v1/auth/resend-activation?email=ahmet@example.com` → `202`

---

## 3. Login (Giriş)

**Endpoint:** `POST /api/v1/auth/authenticate`
**Auth:** ❌ Public

```json
{
  "email": "ahmet@example.com",
  "password": "Test1234!"
}
```

**Response:** `200 OK`

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456",
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

---

## 4. JWT Yapısı

Access token bir JWT'dir. 3 bölümden oluşur: `header.payload.signature`

### Payload Claims

| Claim | Tür | Açıklama |
|-------|-----|----------|
| `sub` | String | Kullanıcı ID (string olarak) |
| `email` | String | Email adresi |
| `authorities` | String[] | Yetkiler (`ROLE_USER`, `ROLE_ADMIN`) |
| `iat` | Number | Oluşturulma zamanı (epoch) |
| `exp` | Number | Son kullanma zamanı (epoch, **15 dakika**) |

### Örnek Decoded Payload

```json
{
  "sub": "1",
  "email": "ahmet@example.com",
  "authorities": ["ROLE_USER"],
  "iat": 1718123456,
  "exp": 1718124356
}
```

> **Access token süresi:** 15 dakika. Süresi dolunca refresh endpoint'i kullanılır.

---

## 5. Refresh (Token Yenileme)

**Endpoint:** `POST /api/v1/auth/refresh`
**Auth:** ❌ Public (refresh token ile çalışır)

```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Response:** `200 OK`

```json
{
  "token": "eyJhbGci...yeni_token",
  "refreshToken": "660f9511-f3ac-52e5-b827-557766551111"
}
```

### Kurallar

- Refresh token opak UUID formatındadır
- **Token rotation:** Her refresh'te eski refresh token iptal edilir, yenisi verilir
- **Geçerlilik:** 7 gün
- Eski refresh token tekrar kullanılamaz

---

## 6. Logout (Çıkış)

**Endpoint:** `POST /api/v1/auth/logout`
**Auth:** ❌ Public (refresh token ile çalışır)

```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Response:** `204 No Content` (boş body)

- Refresh token iptal edilir
- Access token doğal olarak expire olur (blacklist yok)

---

## 7. Username Kontrolü

**Endpoint:** `GET /api/v1/auth/check-username?username={USERNAME}`
**Auth:** ❌ Public

```
GET /api/v1/auth/check-username?username=ahmet_yilmaz
```

**Response:** `200 OK`

```json
false
```

> `true` = müsait, `false` = alınmış

---

## Token Lifecycle Özeti

| Token | Tür | Süre | Yenileme |
|-------|-----|------|----------|
| Access Token | JWT | 15 dakika | Refresh endpoint ile |
| Refresh Token | UUID (opaque) | 7 gün | Rotasyon (her refresh'te yenisi verilir) |
| Activation Token | 6 haneli kod | 10 dakika | Resend endpoint ile |

---

## WebSocket Auth

WebSocket bağlantısı STOMP protokolü ile kurulur:

```
ws://api.contraz.app/ws
```

### STOMP CONNECT

`Authorization` header'ı ile JWT gönderilir:

```
STOMP
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9...
```

Gateway JWT'yi doğrular, downstream'a `X-User-*` header'larını iletir.

---

## İlgili Dokümanlar

- [Auth Endpoint'leri](04-endpoints-auth.md) — Tüm auth endpoint'leri detaylı
- [Hata Yönetimi](03-error-handling.md) — Auth hata kodları (304-315)
- [Genel Bakış](01-overview.md) — Mimari ve genel yapı
