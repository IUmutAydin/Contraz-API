# Ek (Appendix)

Hızlı referans tabloları. Header'lar, JWT claims, enum değerleri, HTTP durum kodları.

---

## Header Referansı

### İstek Header'ları

| Header | Zorunlu | Açıklama |
|--------|---------|----------|
| `Authorization` | Auth gerektiren endpoint'lerde | `Bearer <JWT>` — access token |
| `Content-Type` | Body olan isteklerde | `application/json` |

### Gateway → Downstream Header'ları

Client göndermez. Gateway JWT doğrulaması sonrası downstream servislere ekler.

| Header | Açıklama |
|--------|----------|
| `X-User-Id` | Kullanıcı ID (integer string) |
| `X-User-Email` | Email adresi |
| `X-User-Roles` | Yetkiler (`ROLE_USER`, `ROLE_ADMIN`) — virgülle ayrılmış |
| `X-Gateway-Secret` | Gateway-secret — downstream doğrulaması için |

> Downstream servisler JWT'ye doğrudan erişmez. Sadece bu header'ları okur.

---

## JWT Claims

| Claim | Tür | Açıklama |
|-------|-----|----------|
| `sub` | String | Kullanıcı ID (string olarak saklanır) |
| `email` | String | Email adresi |
| `authorities` | String[] | Yetkiler (`ROLE_USER`, `ROLE_ADMIN`) |
| `iat` | Number | Oluşturulma zamanı (epoch seconds) |
| `exp` | Number | Son kullanma zamanı (epoch seconds, **15 dakika**) |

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

---

## Enum Değerleri

### DebateStatus

| Değer | Açıklama |
|-------|----------|
| `DRAFT` | Taslak |
| `SCHEDULED` | Planlanmış |
| `LIVE` | Canlı |
| `COMPLETED` | Tamamlanmış |
| `CANCELLED` | İptal edilmiş |
| `DEPLETED` | Tükenmiş (otomatik) |

### DebateFormat

| Değer | Açıklama |
|-------|----------|
| `ONE_VS_ONE` | Bire bir |
| `TEAM` | Takım |
| `FREE_FOR_ALL` | Serbest |

### DebateVisibility

| Değer | Açıklama |
|-------|----------|
| `PUBLIC` | Herkes katılabilir (auto-accept) |
| `INVITE_ONLY` | Sadece davet/onay ile |

### ParticipantStatus

| Değer | Açıklama |
|-------|----------|
| `INVITED` | Davet edilmiş |
| `JOIN_REQUESTED` | Katılım isteği gönderilmiş |
| `ACCEPTED` | Kabul edilmiş (aktif katılımcı) |
| `DECLINED` | Daveti reddetmiş |
| `KICKED` | Atılmış |
| `LEFT` | Kendi isteğiyle ayrılmış |

### ParticipantRole

| Değer | Açıklama |
|-------|----------|
| `CREATOR` | Tartışma oluşturucu |
| `PARTICIPANT` | Normal katılımcı |
| `MODERATOR` | Moderatör |

### ParticipantSide

| Değer | Açıklama |
|-------|----------|
| `FOR` | Taraf (destekleyen) |
| `AGAINST` | Karşı taraf |
| `OBSERVER` | Gözlemci (oy verebilir) |

### ReactionType

| Değer | Açıklama |
|-------|----------|
| `FIRE` | 🔥 Ateşli |
| `HEART` | ❤️ Kalp |
| `THUMBS_UP` | 👍 Beğeni |
| `THUMBS_DOWN` | 👎 Beğenmeme |
| `CLAP` | 👏 Alkış |
| `LAUGH` | 😂 Kahkaha |
| `THINKING` | 🤔 Düşünceli |

### VoteStatus

| Değer | Açıklama |
|-------|----------|
| `OPEN` | Oylama açık |
| `CLOSED` | Oylama kapalı (varsayılan) |
| `COMPLETED` | Tartışma tamamlandı, sonuç kesin |

### ResultType

| Değer | Açıklama |
|-------|----------|
| `WINNER` | Kazanan taraf var |
| `DRAW` | Berabere |
| `CANCELLED` | İptal edildi |
| `NO_CONTEST` | Sonuçsuz |

### FileStatus

| Değer | Açıklama |
|-------|----------|
| `PENDING` | Upload URL oluşturuldu, S3'e yüklenmemiş |
| `COMPLETED` | Upload onaylandı, dosya kullanılabilir |
| `FAILED` | Upload gerçekleşmedi veya başarısız |
| `DELETED` | Silinmiş (soft delete) |

---

## HTTP Durum Kodları

| Kod | Anlam | Kullanım |
|-----|-------|----------|
| `200` | OK | Başarılı GET, PUT, PATCH |
| `201` | Created | Başarılı POST (kaynak oluşturma) |
| `202` | Accepted | Asenkron işlem (register, email) |
| `204` | No Content | Başarılı DELETE, logout |
| `400` | Bad Request | Validasyon hatası, geçersiz parametre |
| `401` | Unauthorized | Geçersiz/eksik token, yanlış şifre |
| `403` | Forbidden | Yetkisiz işlem (başkasının tartışmasını silme) |
| `404` | Not Found | Kaynak bulunamadı |
| `409` | Conflict | Duplicate (email/username alınmış) |
| `413` | Content Too Large | Dosya boyutu sınırı aşıldı |
| `415` | Unsupported Media Type | Desteklenmeyen dosya türü |
| `429` | Too Many Requests | Rate limit aşıldı → `Retry-After` header |
| `500` | Internal Server Error | Beklenmeyen hata |

---

## Rate Limit

| Route | Kapasite | Pencere | Key Stratejisi |
|-------|----------|---------|----------------|
| `/api/v1/auth/**` | 10 | 60 saniye | IP |
| `/api/v1/user/**` | 120 | 60 saniye | USER |
| `/api/v1/debates/**` | 60 | 60 saniye | USER |
| `/api/v1/presence/**` | 30 | 60 saniye | USER |
| `/api/v1/files/**` | 30 | 60 saniye | USER |
| `/ws/**` | 30 | 60 saniye | USER |

**429** durumunda `Retry-After` header'ı döner.

---

## Domain Referansı

| Domain | Amaç | Protokol |
|--------|-------|----------|
| `api.contraz.app` | REST API + WebSocket (STOMP) | HTTPS / WSS |
| `media.contraz.app` | S3 presigned URL'lerin host'u | HTTPS |

> `media.contraz.app` S3 presigned URL'lerde kullanılır. API isteği yapılmaz.

---

## Business Error Kod Aralıkları

| Servis | Aralık | Prefix |
|--------|---------|--------|
| debate-service | 400-418 | Tartışma, katılımcı, oylama, tepki, argüman, chat |
| user-service | 304-315 | Auth, kullanıcı yönetimi |
| file-service | 500-599 | Dosya işlemleri |

> Detaylı hata kodları için [Hata Yönetimi](03-error-handling.md).

---

## İlgili Dokümanlar

- [Genel Bakış](01-overview.md) — Mimari ve genel yapı
- [Kimlik Doğrulama](02-authentication.md) — JWT yapısı ve lifecycle
- [Hata Yönetimi](03-error-handling.md) — Tüm business error kodları
- [İş Kuralları](14-business-rules.md) — Domain iş kuralları
