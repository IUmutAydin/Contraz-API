# Hata Yönetimi (Error Handling)

Error response formatı, HTTP durum kodları ve tüm business error kodları.

---

## Standart Error Response (user-service & debate-service)

```json
{
  "code": 400,
  "status": "NOT_FOUND",
  "message": "Debate not found"
}
```

| Alan | Tür | Açıklama |
|------|-----|----------|
| `code` | int | Business error kodu (servise özel aralık) |
| `status` | string | HTTP durum adı |
| `message` | string | İnsan-okunabilir açıklama (İngilizce) |

> **file-service** farklı format kullanır. Detaylar aşağıda.

---

## File-Service Error Formatı

```json
{
  "businessCode": 500,
  "message": "File not found",
  "httpStatus": "NOT_FOUND"
}
```

---

## Validasyon Hatası Formatı

Request body validasyon hatası durumunda:

```json
{
  "validationErrors": [
    "firstName: First name is required",
    "password: Password must contain at least one uppercase letter, one lowercase letter, one digit and one special character"
  ]
}
```

---

## HTTP Durum Kodları

| Kod | Anlam | Kullanım |
|-----|-------|----------|
| `200` | OK | Başarılı GET, PUT, PATCH |
| `201` | Created | Başarılı POST (kaynak oluşturma) |
| `202` | Accepted | Asenkron işlem başlatıldı (register, email gönderimi) |
| `204` | No Content | Başarılı DELETE, logout |
| `400` | Bad Request | Validasyon hatası, geçersiz parametre |
| `401` | Unauthorized | Geçersiz/eksik token, yanlış şifre |
| `403` | Forbidden | Yetkisiz işlem (başkasının tartışmasını silme) |
| `404` | Not Found | Kaynak bulunamadı |
| `409` | Conflict | Duplicate (email/username alınmış, zaten katılmış) |
| `413` | Content Too Large | Dosya boyutu sınırı aşıldı |
| `415` | Unsupported Media Type | Desteklenmeyen dosya türü |
| `429` | Too Many Requests | Rate limit aşıldı → `Retry-After` header |
| `500` | Internal Server Error | Beklenmeyen hata |

---

## Rate Limit (429) Response

```http
HTTP/1.1 429 Too Many Requests
Retry-After: 45
Content-Type: application/json

{
  "code": 429,
  "status": "TOO_MANY_REQUESTS",
  "message": "Rate limit exceeded. Please try again later."
}
```

---

## Business Error Kodları

### debate-service (400-418)

| Kod | HTTP | Sabit İsim | Açıklama |
|-----|------|-----------|----------|
| 400 | 404 | `DEBATE_NOT_FOUND` | Tartışma bulunamadı |
| 401 | 403 | `DEBATE_NOT_LIVE` | Tartışma canlı değil |
| 402 | 403 | `DEBATE_ACCESS_DENIED` | Tartışmaya erişim izni yok |
| 403 | 403 | `NOT_PARTICIPANT` | Tartışma katılımcısı değilsiniz |
| 404 | 403 | `OBSERVER_NOT_ALLOWED` | Gözlemciler bu işlemi yapamaz |
| 405 | 403 | `NOT_OWNER` | Sadece kendi içeriğinizi düzenleyebilirsiniz |
| 406 | 404 | `ARGUMENT_NOT_FOUND` | Argüman bulunamadı |
| 407 | 404 | `MESSAGE_NOT_FOUND` | Mesaj bulunamadı |
| 408 | 400 | `JOIN_REQUEST_ALREADY_PENDING` | Zaten bekleyen bir katılım isteğiniz var |
| 409 | 403 | `NOT_CREATOR_OR_MODERATOR` | Sadece oluşturucu veya moderatör yapabilir |
| 410 | 400 | `CANNOT_REMOVE_CREATOR_ROLE` | Oluşturucu rolü kaldırılamaz |
| 411 | 400 | `INVALID_DEBATE_STATUS` | Geçersiz tartışma durumu |
| 412 | 403 | `NOT_CREATOR` | Sadece oluşturucu yapabilir |
| 413 | 400 | `DEBATE_FULL` | Tartışma maksimum katılımcı sayısına ulaştı |
| 414 | 404 | `TAG_NOT_FOUND` | Tag bulunamadı |
| 415 | 403 | `ONLY_OBSERVER_CAN_VOTE` | Sadece gözlemciler oy verebilir |
| 416 | 400 | `DUPLICATE_REACTION` | Bu argümana zaten tepki verdiniz |
| 417 | 404 | `REACTION_NOT_FOUND` | Tepki bulunamadı |
| 418 | 403 | `VOTING_NOT_OPEN` | Bu tartışma için oylama açık değil |

### user-service (304-315)

| Kod | HTTP | Sabit İsim | Açıklama |
|-----|------|-----------|----------|
| 304 | 401 | `BAD_CREDENTIALS` | Email veya şifre yanlış |
| 305 | 400 | `ACTIVATION_TOKEN_INVALID` | Aktivasyon kodu geçersiz |
| 307 | 404 | `USER_NOT_FOUND` | Kullanıcı bulunamadı |
| 309 | 409 | `USER_ALREADY_EXISTS` | Email veya username zaten kayıtlı |
| 310 | 400 | `ACCOUNT_ALREADY_ACTIVATED` | Hesap zaten aktifleştirilmiş |
| 311 | 400 | `PASSWORD_MISMATCH` | Şifre onayı eşleşmiyor |
| 312 | 400 | `INCORRECT_PASSWORD` | Mevcut şifre yanlış |
| 313 | 401 | `REFRESH_TOKEN_INVALID` | Refresh token geçersiz veya süresi dolmuş |
| 314 | 403 | `ACCOUNT_DISABLED` | Hesap devre dışı |
| 315 | 403 | `ACCOUNT_LOCKED` | Hesap kilitli |

### file-service (500-599)

| Kod | HTTP | Sabit İsim | Açıklama |
|-----|------|-----------|----------|
| 500 | 404 | `FILE_NOT_FOUND` | Dosya bulunamadı |
| 501 | 413 | `FILE_TOO_LARGE` | Dosya boyutu sınırı aşıyor |
| 502 | 415 | `UNSUPPORTED_FILE_TYPE` | Dosya türü desteklenmiyor |
| 504 | 403 | `FILE_OWNERSHIP_ERROR` | Dosya erişim izni yok |
| 505 | 403 | `PARTICIPANT_CHECK_FAILED` | Katılımcı doğrulaması başarısız |
| 510 | 400 | `VALIDATION_ERROR` | Validasyon hatası |
| 599 | 500 | `INTERNAL_ERROR` | Beklenmeyen hata |

---

## Hata Kodu Aralıkları

| Servis | Aralık | Prefix |
|--------|---------|--------|
| debate-service | 400-418 | Debate, participant, vote, reaction, argument, chat |
| user-service | 304-315 | Auth, user management |
| file-service | 500-599 | File operations |

> `code: 0` = `NO_CODE` — tüm servislerde tanımlı, implementasyon harici hatalar için.

---

## İlgili Dokümanlar

- [Auth Endpoint'leri](04-endpoints-auth.md) — Auth hataları bağlamında
- [User Endpoint'leri](05-endpoints-user.md) — User işlemleri hataları
- [Debate Endpoint'leri](06-endpoints-debate.md) — Debate hataları
- [Participant Endpoint'leri](07-endpoints-participants.md) — Participant hataları
