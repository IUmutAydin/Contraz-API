# Participant Endpoint'leri

Katılımcı yönetimi. Toplam 11 endpoint.

> Base URL: `https://api.contraz.app/api/v1`
> Tüm endpoint'ler `Authorization: Bearer <JWT>` gerektirir.

---

## Enum Değerleri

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

---

## Gömülü Nesne: UserInfo

| Alan | Tür | Açıklama |
|------|-----|----------|
| `userId` | int | Kullanıcı ID |
| `firstName` | string | Ad |
| `lastName` | string | Soyad |
| `userName` | string | Kullanıcı adı |
| `profilePictureId` | string? | Profil resmi dosya ID |

---

## ParticipantResponse

| Alan | Tür | Açıklama |
|------|-----|----------|
| `id` | int | Katılımcı kayıt ID |
| `user` | UserInfo | Kullanıcı bilgisi |
| `side` | string | Taraf (FOR/AGAINST/OBSERVER) |
| `role` | string | Rol (CREATOR/PARTICIPANT/MODERATOR) |
| `status` | string | Durum (INVITED/JOIN_REQUESTED/ACCEPTED/...) |

---

## Katılım Flow'ları

### PUBLIC Tartışma

```
Kullanıcı join → otomatik ACCEPTED (OBSERVER tarafında)
```

### INVITE_ONLY Tartışma — Join İsteği

```
Kullanıcı join → JOIN_REQUESTED → Creator approve → ACCEPTED
```

### INVITE_ONLY Tartışma — Davet

```
Creator invite → kullanıcı INVITED → kullanıcı accept → ACCEPTED
```

---

## GET /debates/{id}/participants

**Auth:** ✅ Bearer
**Açıklama:** Tartışmanın katılımcılarını listele. Sayfalanmış ve filtrelenebilir.

**Path Params:**

| Param | Tür | Zorunlu |
|-------|-----|---------|
| `id` | int | ✅ Debate ID |

**Query Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `status` | ParticipantStatus? | ❌ | Durum filtresi |
| `role` | ParticipantRole? | ❌ | Rol filtresi |
| `side` | ParticipantSide? | ❌ | Taraf filtresi |
| `page` | int | ❌ | Sayfa (varsayılan: 0) |
| `size` | int | ❌ | Sayfa boyutu (varsayılan: 50) |
| `sort` | string | ❌ | `createdAt,asc` (varsayılan) |

**Response:** `200 OK` → `Page<ParticipantResponse>`

**curl:**

```bash
curl -s -w "\n%{http_code}" "https://api.contraz.app/api/v1/debates/1/participants?status=ACCEPTED&size=50" \
  -H "Authorization: Bearer <TOKEN>"
```

---

## POST /debates/{id}/join

**Auth:** ✅ Bearer
**Açıklama:** Tartışmaya katıl. Varsayılan taraf: `OBSERVER`.

**Davranış:**

| Visibility | Sonuç |
|------------|-------|
| `PUBLIC` | `ACCEPTED` (otomatik) |
| `INVITE_ONLY` | `JOIN_REQUESTED` (creator onayı gerekli) |

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/join \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma bulunamadı |
| 408 | 400 | Zaten bekleyen katılım isteği var |
| 413 | 400 | Tartışma maksimum katılımcı sayısına ulaştı |

---

## POST /debates/{id}/invite

**Auth:** ✅ Bearer (Creator veya Moderator)
**Açıklama:** Bir kullanıcıyı tartışmaya davet et. Sadece creator ve moderator yapabilir.

**Request:**

```json
{
  "userId": 2
}
```

| Alan | Tür | Zorunlu |
|------|-----|---------|
| `userId` | int | ✅ Davet edilecek kullanıcı ID |

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/invite \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"userId":2}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya kullanıcı bulunamadı |
| 409 | 403 | Creator veya moderator değilsiniz |
| 413 | 400 | Tartışma dolu |

---

## POST /debates/{id}/accept

**Auth:** ✅ Bearer
**Açıklama:** Davet edilen kullanıcının daveti kabul etmesi.

**Kullanıcı akışı:**
1. Creator/Moderator `invite` → kullanıcı `INVITED`
2. Kullanıcı `accept` → `ACCEPTED`

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/accept \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya davet bulunamadı |

---

## POST /debates/{id}/approve/{userId}

**Auth:** ✅ Bearer (Creator veya Moderator)
**Açıklama:** Bekleyen katılım isteğini onayla. `JOIN_REQUESTED` → `ACCEPTED`.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `userId` | int | ✅ | Onaylanacak kullanıcı ID |

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/approve/2 \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya katılımcı bulunamadı |
| 409 | 403 | Creator veya moderator değilsiniz |

---

## POST /debates/{id}/decline

**Auth:** ✅ Bearer
**Açıklama:** Davet edilen kullanıcının daveti reddetmesi.

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/decline \
  -H "Authorization: Bearer <TOKEN>"
```

---

## POST /debates/{id}/leave

**Auth:** ✅ Bearer
**Açıklama:** Tartışmadan ayrıl. Creator ve moderator ayrılamaz (önce rol transferi gerekli).

**Response:** `200 OK` (boş body)

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/leave \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya katılım bulunamadı |
| 410 | 400 | Creator veya moderator rolüyle ayrılamazsınız |

---

## DELETE /debates/{id}/kick/{userId}

**Auth:** ✅ Bearer (Creator veya Moderator)
**Açıklama:** Katılımcıyı tartışmadan at. Sadece creator ve moderator yapabilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `userId` | int | ✅ | Atılacak kullanıcı ID |

**Response:** `204 No Content`

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/debates/1/kick/2 \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya katılımcı bulunamadı |
| 409 | 403 | Creator veya moderator değilsiniz |

---

## POST /debates/{id}/moderator/{userId}

**Auth:** ✅ Bearer (Sadece Creator)
**Açıklama:** Katılımcıyı moderatör yap. Sadece creator atayabilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `userId` | int | ✅ | Moderatör yapılacak kullanıcı ID |

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X POST https://api.contraz.app/api/v1/debates/1/moderator/2 \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya katılımcı bulunamadı |
| 412 | 403 | Creator değilsiniz |
| 410 | 400 | Kullanıcı zaten moderatör |

---

## DELETE /debates/{id}/moderator/{userId}

**Auth:** ✅ Bearer (Sadece Creator)
**Açıklama:** Moderatör rolünü kaldır, normal katılımcı yap. Sadece creator yapabilir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `userId` | int | ✅ | Rolü kaldırılacak kullanıcı ID |

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X DELETE https://api.contraz.app/api/v1/debates/1/moderator/2 \
  -H "Authorization: Bearer <TOKEN>"
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya katılımcı bulunamadı |
| 410 | 400 | Creator rolü kaldırılamaz |
| 412 | 403 | Creator değilsiniz |

---

## PATCH /debates/{id}/side/{userId}

**Auth:** ✅ Bearer (Creator veya Moderator)
**Açıklama:** Katılımcının tarafını değiştir.

**Path Params:**

| Param | Tür | Zorunlu | Açıklama |
|-------|-----|---------|----------|
| `id` | int | ✅ | Debate ID |
| `userId` | int | ✅ | Tarafı değiştirilecek kullanıcı ID |

**Request:**

```json
{
  "side": "FOR"
}
```

| Alan | Tür | Zorunlu | Açıklama |
|------|-----|---------|----------|
| `side` | ParticipantSide | ✅ | Yeni taraf |

**Response:** `200 OK` → ParticipantResponse

**curl:**

```bash
curl -s -w "\n%{http_code}" -X PATCH https://api.contraz.app/api/v1/debates/1/side/2 \
  -H "Authorization: Bearer <TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"side":"FOR"}'
```

**Hatalar:**

| Kod | HTTP | Açıklama |
|-----|------|----------|
| 400 | 404 | Tartışma veya katılımcı bulunamadı |
| 409 | 403 | Creator veya moderator değilsiniz |

---

## Yetki Matrisi

| İşlem | Creator | Moderator | Participant |
|-------|---------|-----------|-------------|
| Invite | ✅ | ✅ | ❌ |
| Approve join | ✅ | ✅ | ❌ |
| Kick | ✅ | ✅ | ❌ |
| Assign moderator | ✅ | ❌ | ❌ |
| Remove moderator | ✅ | ❌ | ❌ |
| Change side | ✅ | ✅ | ❌ |
| Leave | ❌ (rol transfer gerekli) | ❌ (rol transfer gerekli) | ✅ |
| Accept invite | — (kendi daveti) | — | ✅ |
| Decline invite | — | — | ✅ |

---

## Katılım Durum Geçişleri

```
                    ┌──→ ACCEPTED ──→ LEFT
                    │        ↑
INVITED ──→ accept ─┘        │
   │                         │
   └──→ DECLINED      JOIN_REQUESTED ──→ approve ──→ ACCEPTED ──→ KICKED
                            (INVITE_ONLY)              ↑
                                                        │
                                              join (PUBLIC) ──→ ACCEPTED
```

---

## Özet Tablosu

| # | Method | Path | Yetki | Açıklama |
|---|--------|------|-------|----------|
| 1 | GET | `/{id}/participants` | Bearer | Katılımcı listesi |
| 2 | POST | `/{id}/join` | Bearer | Katıl |
| 3 | POST | `/{id}/invite` | Creator/Moderator | Davet gönder |
| 4 | POST | `/{id}/accept` | Bearer (davetli) | Daveti kabul et |
| 5 | POST | `/{id}/approve/{userId}` | Creator/Moderator | İsteği onayla |
| 6 | POST | `/{id}/decline` | Bearer (davetli) | Daveti reddet |
| 7 | POST | `/{id}/leave` | Bearer | Ayrıl |
| 8 | DELETE | `/{id}/kick/{userId}` | Creator/Moderator | Katılımcı at |
| 9 | POST | `/{id}/moderator/{userId}` | Creator | Moderatör ata |
| 10 | DELETE | `/{id}/moderator/{userId}` | Creator | Moderatör kaldır |
| 11 | PATCH | `/{id}/side/{userId}` | Creator/Moderator | Taraf değiştir |

---

## İlgili Dokümanlar

- [Debate Endpoint'leri](06-endpoints-debate.md) — Tartışma CRUD ve session
- [Hata Yönetimi](03-error-handling.md) — debate-service hata kodları
- [Genel Bakış](01-overview.md) — Mimari ve genel yapı
