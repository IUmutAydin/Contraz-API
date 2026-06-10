# User Endpoint'leri

Hesap yönetimi (8) + Profil (2) = 10 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.

---

## PUT vs PATCH

| İşlem | Açıklama |
|-------|----------|
| **PUT** | Tüm alanları değiştirir. Gönderilmeyen alanlar `null` olur. |
| **PATCH** | Sadece gönderilen alanları günceller. Gönderilmeyen alanlar değişmez. |

---

## GET /user/me

**Auth:** ✅ Bearer
**Açıklama:** Giriş yapmış kullanıcının bilgilerini getir.

**Response:** `200 OK`

```json
{
  "id": 1,
  "firstName": "Ahmet",
  "lastName": "Yılmaz",
  "email": "ahmet@example.com",
  "userName": "ahmet_yilmaz",
  "enabled": true,
  "birthDate": "1995-06-15"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" https://api.contraz.app/api/v1/user/me \
  -H "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456"
```

---

## PUT /user/me

**Auth:** ✅ Bearer
**Açıklama:** Kullanıcı bilgilerinin tam güncellemesi. Tüm gönderilmeyen alanlar `null` olur.

**Request:**

```json
{
  "firstName": "Ahmet",
  "lastName": "Yılmaz",
  "userName": "ahmet_yilmaz",
  "birthDate": "1995-06-15",
  "email": "ahmet@example.com"
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `firstName` | string | ❌ | 2-50 karakter |
| `lastName` | string | ❌ | 2-50 karakter |
| `userName` | string | ❌ | 3-30 karakter, `[a-zA-Z0-9_]` |
| `birthDate` | string | ❌ | `YYYY-MM-DD`, geçmiş tarih |
| `email` | string | ❌ | Geçerli email formatı |

**Response:** `200 OK` → [UserResponse](#get-userme) ile aynı

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PUT https://api.contraz.app/api/v1/user/me \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"firstName":"Ahmet","lastName":"Yılmaz","userName":"ahmet_yilmaz","birthDate":"1995-06-15","email":"ahmet@example.com"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| — | 400 | Validasyon hatası |
| 309 | 409 | Email veya username başka kullanıcı tarafından alınmış |

---

## PATCH /user/me

**Auth:** ✅ Bearer
**Açıklama:** Kullanıcı bilgilerinin kısmi güncellemesi. Sadece gönderilen alanlar güncellenir.

**Request:**

```json
{
  "firstName": "Ahmet Can"
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `firstName` | string? | ❌ | 2-50 karakter |
| `lastName` | string? | ❌ | 2-50 karakter |
| `userName` | string? | ❌ | 3-30 karakter, `[a-zA-Z0-9_]` |
| `birthDate` | string? | ❌ | `YYYY-MM-DD` |

> **Not:** `email` PATCH ile güncellenemez. Email değişikliği için `/change-email` endpoint'ini kullan.

**Response:** `200 OK` → [UserResponse](#get-userme) ile aynı

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PATCH https://api.contraz.app/api/v1/user/me \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"firstName":"Ahmet Can"}'
```

---

## DELETE /user/me

**Auth:** ✅ Bearer
**Açıklama:** Hesap silme. Soft delete (varsayılan) veya hard delete.

**Params:**

| Param | Tür | Varsayılan | Açıklama |
|-------|-----|-----------|----------|
| `permanent` | boolean | `false` | `true` = fiziksel silme |

**Request:**

```json
{
  "password": "Test1234!"
}
```

| Alan | Tür | Zorunlu |
|------|-----|---------|
| `password` | string | ✅ |

**Response:** `204 No Content`

| Silme Türü | `permanent` | Davranış |
|-------------|-------------|----------|
| Soft | `false` | `enabled=false`, `deleted=true`. Veriler saklanır. |
| Hard | `true` | Fiziksel silme. Tüm veriler kalıcı olarak silinir. |

**curl (soft):**

```bash
curl -s -w "\n%{http_code}" -X DELETE "https://api.contraz.app/api/v1/user/me" \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"password":"Test1234!"}'
```

**curl (hard):**

```bash
curl -s -w "\n%{http_code}" -X DELETE "https://api.contraz.app/api/v1/user/me?permanent=true" \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"password":"Test1234!"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 312 | 400 | Mevcut şifre yanlış |

---

## POST /user/me/change-email

**Auth:** ✅ Bearer
**Açıklama:** Email değişiklik talebi. Yeni email'e doğrulama kodu gönderilir.

**Request:**

```json
{
  "newEmail": "ahmet.new@example.com",
  "password": "Test1234!"
}
```

| Alan | Tür | Zorunlu |
|------|-----|---------|
| `newEmail` | string | ✅ Geçerli email |
| `password` | string | ✅ Mevcut şifre |

**Response:** `202 Accepted` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/user/me/change-email \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"newEmail":"ahmet.new@example.com","password":"Test1234!"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 312 | 400 | Mevcut şifre yanlış |
| 309 | 409 | Yeni email başka kullanıcı tarafından alınmış |

---

## POST /user/me/confirm-email

**Auth:** ✅ Bearer
**Açıklama:** Email değişiklik onayı. Yeni email'e gönderilen doğrulama kodu ile.

**Request:**

```json
{
  "token": "482917",
  "newEmail": "ahmet.new@example.com"
}
```

| Alan | Tür | Zorunlu |
|------|-----|---------|
| `token` | string | ✅ |
| `newEmail` | string | ✅ |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/user/me/confirm-email \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"token":"482917","newEmail":"ahmet.new@example.com"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 305 | 400 | Doğrulama kodu geçersiz veya süresi dolmuş |

---

## POST /user/me/change-password

**Auth:** ✅ Bearer
**Açıklama:** Şifre değişiklik talebi. Mevcut şifre doğrulanır, doğrulama kodu gönderilir.

**Request:**

```json
{
  "currentPassword": "Test1234!",
  "newPassword": "NewTest5678@",
  "confirmPassword": "NewTest5678@"
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `currentPassword` | string | ✅ | Mevcut şifre |
| `newPassword` | string | ✅ | 8-128 karakter; 1 büyük, 1 küçük, 1 rakam, 1 özel |
| `confirmPassword` | string | ✅ | `newPassword` ile eşleşmeli |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/user/me/change-password \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"currentPassword":"Test1234!","newPassword":"NewTest5678@","confirmPassword":"NewTest5678@"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 312 | 400 | Mevcut şifre yanlış |
| 311 | 400 | Şifre onayı eşleşmiyor |

---

## POST /user/me/confirm-password

**Auth:** ✅ Bearer
**Açıklama:** Şifre değişiklik onayı. Doğrulama kodu ile yeni şifre set edilir.

**Request:**

```json
{
  "token": "482917",
  "newPassword": "NewTest5678@"
}
```

| Alan | Tür | Zorunlu | Kurallar |
|------|-----|---------|----------|
| `token` | string | ✅ | Doğrulama kodu |
| `newPassword` | string | ✅ | 8-128 karakter; 1 büyük, 1 küçük, 1 rakam, 1 özel |

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/user/me/confirm-password \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"token":"482917","newPassword":"NewTest5678@"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 305 | 400 | Doğrulama kodu geçersiz veya süresi dolmuş |

---

## Email Değişiklik Flow'u

```
change-email → 202 (kod yeni email'e) → confirm-email → 200 (email değişti)
```

## Şifre Değişiklik Flow'u

```
change-password → 200 (kod gönderildi) → confirm-password → 200 (şifre değişti)
```

---

## Profil Endpoint'leri

### GET /user/me/profile

**Auth:** ✅ Bearer
**Açıklama:** Kullanıcı profil bilgilerini getir.

**Response:** `200 OK`

```json
{
  "userId": 1,
  "bio": "Tartışma tutkunu bir yazılımcı",
  "education": "Bilgisayar Mühendisliği — İTÜ",
  "profilePictureId": "42",
  "location": "İstanbul, Türkiye"
}
```

**curl:**

```bash
curl -s -w "\n%{http_code}" https://api.contraz.app/api/v1/user/me/profile \
  -H "Authorization: Bearer <TOKEN>"
```

---

### PUT /user/me/profile

**Auth:** ✅ Bearer
**Açıklama:** Profil güncelleme. Sadece gönderilen alanlar güncellenir (null olanlar sıfırlanır).

**Request:**

```json
{
  "bio": "Tartışma tutkunu bir yazılımcı",
  "education": "Bilgisayar Mühendisliği — İTÜ",
  "profilePictureId": "42",
  "location": "İstanbul, Türkiye"
}
```

| Alan | Tür | Zorunlu | Max Uzunluk |
|------|-----|---------|-------------|
| `bio` | string? | ❌ | 500 |
| `education` | string? | ❌ | 255 |
| `profilePictureId` | string? | ❌ | 500 |
| `location` | string? | ❌ | 255 |

**Response:** `200 OK` → ProfilResponse ile aynı

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PUT https://api.contraz.app/api/v1/user/me/profile \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"bio":"Tartışma tutkunu bir yazılımcı","education":"Bilgisayar Mühendisliği — İTÜ","location":"İstanbul, Türkiye"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| — | 400 | Validasyon hatası |

---

## Özet Tablosu

| # | Method | Path | Açıklama |
|---|--------|------|----------|
| 1 | GET | `/user/me` | Kullanıcı bilgisi |
| 2 | PUT | `/user/me` | Tam güncelleme |
| 3 | PATCH | `/user/me` | Kısmi güncelleme |
| 4 | DELETE | `/user/me` | Hesap silme |
| 5 | POST | `/user/me/change-email` | Email değişiklik talebi |
| 6 | POST | `/user/me/confirm-email` | Email değişiklik onayı |
| 7 | POST | `/user/me/change-password` | Şifre değişiklik talebi |
| 8 | POST | `/user/me/confirm-password` | Şifre değişiklik onayı |
| 9 | GET | `/user/me/profile` | Profil bilgisi |
| 10 | PUT | `/user/me/profile` | Profil güncelleme |

---

## İlgili Dokümanlar

- [Auth Endpoint'leri](04-endpoints-auth.md) — Kayıt, giriş, token
- [Hata Yönetimi](03-error-handling.md) — user-service hata kodları
- [Genel Bakış](01-overview.md) — Mimari ve genel yapı
