# Auth Endpoint'leri

Kimlik doğrulama ve hesap yönetimi endpoint'leri. Toplam 7 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Auth gerektirmeyen tüm endpoint'ler `❌ Public` olarak işaretlenmiştir.

---

## POST /auth/register

**Auth:** ❌ Public
**Açıklama:** Yeni kullanıcı kaydı. Aktivasyon kodu email'e gönderilir. Hesap aktifleştirilene kadar giriş yapılamaz.

**Request:**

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

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `firstName` | string | ✅ | 2-50 karakter |
| `lastName` | string | ✅ | 2-50 karakter |
| `userName` | string | ✅ | 3-30 karakter, `[a-zA-Z0-9_]` |
| `birthDate` | string | ✅ | `YYYY-MM-DD`, geçmiş tarih |
| `email` | string | ✅ | Geçerli email formatı |
| `password` | string | ✅ | 8-128 karakter; 1 büyük, 1 küçük, 1 rakam, 1 özel |

**Response:** `202 Accepted` (boş body)

**curl:**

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

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| — | 400 | Validasyon hatası |
| 309 | 409 | Email veya username zaten kayıtlı |

---

## GET /auth/check-username

**Auth:** ❌ Public
**Açıklama:** Username müsaitlik kontrolü.

**Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `username` | string | ✅ |

**Response:** `200 OK`

```json
true
```

> `true` = müsait, `false` = alınmış

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/auth/check-username?username=ahmet_yilmaz"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| — | 400 | Username parametresi eksik veya geçersiz |

---

## POST /auth/authenticate

**Auth:** ❌ Public
**Açıklama:** Email ve şifre ile giriş. JWT access token + refresh token döner. Hesap aktifleştirilmiş olmalı.

**Request:**

```json
{
  "email": "ahmet@example.com",
  "password": "Test1234!"
}
```

| Alan | Tür | Zorunlu |
|------|-----|---------|
| `email` | string | ✅ |
| `password` | string | ✅ |

**Response:** `200 OK`

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456",
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/auth/authenticate \
  -H "Content-Type: application/json" \
  -d '{
    "email": "ahmet@example.com",
    "password": "Test1234!"
  }'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 304 | 401 | Email veya şifre yanlış |
| 314 | 403 | Hesap devre dışı |
| 315 | 403 | Hesap kilitli |

---

## POST /auth/refresh

**Auth:** ❌ Public
**Açıklama:** Refresh token ile yeni token çifti al. Eski refresh token iptal edilir (rotation).

**Request:**

```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

| Alan | Tür | Zorunlu |
|------|-----|---------|
| `refreshToken` | string | ✅ |

**Response:** `200 OK`

```json
{
  "token": "eyJhbGci...yeni_jwt_token",
  "refreshToken": "660f9511-f3ac-52e5-b827-557766551111"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
  }'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 313 | 401 | Refresh token geçersiz veya süresi dolmuş |

---

## POST /auth/logout

**Auth:** ❌ Public
**Açıklama:** Refresh token'ı iptal eder. Access token doğal olarak expire olur.

**Request:**

```json
{
  "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
}
```

**Response:** `204 No Content` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/auth/logout \
  -H "Content-Type: application/json" \
  -d '{
    "refreshToken": "550e8400-e29b-41d4-a716-446655440000"
  }'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 313 | 401 | Refresh token geçersiz |

---

## GET /auth/activate-account

**Auth:** ❌ Public
**Açıklama:** Email'e gönderilen 6 haneli aktivasyon kodu ile hesabı aktifleştir.

**Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `token` | string | ✅ | 6 haneli aktivasyon kodu |
| `email` | string | ✅ | Hesabın email adresi |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/auth/activate-account?token=482917&email=ahmet@example.com"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 305 | 400 | Aktivasyon kodu geçersiz veya süresi dolmuş |
| 310 | 400 | Hesap zaten aktifleştirilmiş |

---

## POST /auth/resend-activation

**Auth:** ❌ Public
**Açıklama:** Aktivasyon email'ini tekrar gönder. Hesap varsa ve henüz aktifleştirilmediyse yeni kod gönderilir.

**Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `email` | string | ✅ |

**Response:** `202 Accepted` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST "https://api.contraz.app/api/v1/auth/resend-activation?email=ahmet@example.com"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 307 | 404 | Bu email ile kayıtlı kullanıcı yok |
| 309 | 409 | Hesap zaten aktifleştirilmiş |

---

## Özet Tablosu

| # | Method | Path | Auth | Response |
|---|--------|------|------|----------|
| 1 | POST | `/auth/register` | ❌ | 202 |
| 2 | GET | `/auth/check-username` | ❌ | 200 `boolean` |
| 3 | POST | `/auth/authenticate` | ❌ | 200 `{ token, refreshToken }` |
| 4 | POST | `/auth/refresh` | ❌ | 200 `{ token, refreshToken }` |
| 5 | POST | `/auth/logout` | ❌ | 204 |
| 6 | GET | `/auth/activate-account` | ❌ | 200 |
| 7 | POST | `/auth/resend-activation` | ❌ | 202 |

---

## İlgili Dokümanlar

- [Kimlik Doğrulama](02-authentication.md) — JWT yapısı ve token lifecycle
- [Hata Yönetimi](03-error-handling.md) — user-service hata kodları (304-315)
- [User Endpoint'leri](05-endpoints-user.md) — Hesap ve profil yönetimi
