# Debate Yaşam Döngüsü

## State Machine

DRAFT ───────┐
             ├──start──▶ LIVE ──end──▶ COMPLETED
SCHEDULED ───┘             │
     └──cancel──▶ CANCELLED

LIVE ──(son creator/mod, 300sn)──▶ DEPLETED

| İşlem | Yetki |
|--------|-------|
| Oluştur | Herkes |
| Güncelle/Sil | CREATOR |
| start/end/cancel | CREATOR, MODERATOR |
| DEPLETED | Otomatik (300sn grace period) |

DEPLETED mekanizması için → Detay: 10-presence.md

### End ve cancel koşulları

- `POST /debates/{id}/end` yalnız `LIVE` debate üzerinde creator veya moderator tarafından çağrılabilir.
- Debate'in `voteStatus` değeri `OPEN` ise end reddedilir (`400`, `DEBATE_STATE_INVALID`). Client önce `POST /debates/{id}/vote/close` çağırmalı, ardından end isteği göndermelidir.
- Oylama hiç açılmamış veya daha önce kapatılmışsa end işlemi devam eder. Oylama kapanırken Redis snapshot'ı `DebateOutcome` içine yazılmışsa bu outcome korunur.
- `POST /debates/{id}/cancel` yalnız `SCHEDULED` debate üzerinde creator veya moderator tarafından çağrılabilir. `DRAFT`, `LIVE`, `COMPLETED`, `CANCELLED` ve `DEPLETED` durumları cancel için geçersizdir (`400`, `DEBATE_STATE_INVALID`).
- Cancel edilen debate için `DebateOutcome` oluşturulmaz; sonuç endpoint'leri boş sonuç döndürür.
- `DEPLETED`, son creator/moderator ayrıldıktan sonra çalışan otomatik orphan-room temizliğidir. Client bu geçişi başlatamaz; vote close yerine kullanılmaz.

## Oluşturma

format, visibility, maxParticipants (max 20, observer hariç), tags (sadece mevcut tag'lerden) ve isteğe bağlı `clubId` alınır. `CLUB` visibility kullanıldığında `clubId` zorunludur; creator ilgili club'ta accepted member olmalıdır. Club id oluşturma sonrasında PUT/PATCH ile değiştirilemez.

## WS Event'leri

Hepsi `/topic/debate/{id}` broadcast'ine, `WsSessionPayload` data tipi ile yayınlanır. Kişisel lifecycle bildirimleri notification-service tarafından ayrı notification WebSocket'inde gönderilir. Detay: 09-websocket.md ve 11-client-social-and-notifications.md

| Event | Tetikleyici REST |
|-------|-----------------|
| DEBATE_STARTED | POST /debates/{id}/start |
| DEBATE_COMPLETED | POST /debates/{id}/end |
| DEBATE_CANCELLED | POST /debates/{id}/cancel |
| DEBATE_UPDATED | PUT/PATCH /debates/{id} |
| DEBATE_DELETED | DELETE /debates/{id} |
| DEBATE_DEPLETED | Otomatik (300sn timer) |

**WsSessionPayload:** debateId, title, status, format, visibility, tags (List\<String\>), startedAt (Instant), endedAt (Instant)

## Listeleme

| Endpoint | Pagination | Kaynak |
|----------|-----------|--------|
| GET /debates | Page-based (Spring Pageable) | MongoDB |
| GET /debates/participated | Page-based (Spring Pageable) | MongoDB |
| GET /debates/live | YOK | Redis cache |
| GET /debates/tags | YOK (liste) | PostgreSQL |
| GET /debates/{id} | YOK | Redis / MongoDB |

**GET /debates** — Spring Pageable (`page`, `size`, `sort` parametreleri)
- Default sort: `createdAt,DESC`
- Sort alanları: createdAt, scheduledAt, startedAt, title, debateId
- Filtreler: status, visibility, format, tags (List\<String\>), search (title/description), creatorId
- Club scope filtresi yoktur; liste genel ve herkese açıktır. Club membership veya club visibility ek bir liste kısıtlaması oluşturmaz.
- Response: `Page<DebateListResponse>` (content, totalPages, totalElements, ...)

**GET /debates/participated** — `userId` zorunludur; belirtilen kullanıcının `DECLINED` dışındaki participant kayıtlarına ait debate'leri sayfalı döner. `JOIN_REQUESTED` kayıtları dahildir.

**GET /debates/live** — Filtreli liste (pagination yok)
- Filtreler: format, visibility, tags, search
- Kaynak Redis LIVE cache'tir. Cache'teki club özeti yalnız `clubId`, `clubTitle` ve `clubBannerRef` alanlarından oluşur.
- Club'a özel scope, üyelik veya `clubId` filtresi uygulanmaz.

**GET /debates/tags** — Tüm tag'ler, kullanım sayısı ile

## Error Codes

Açıklamalar → Detay: 08-error-codes.md

| Endpoint | Error Codes |
|----------|-------------|
| POST /debates | 414 (TAG_NOT_FOUND) |
| PUT/PATCH/DELETE /debates/{id} | 400 (DEBATE_NOT_FOUND), 405 (CREATOR_PERMISSION_REQUIRED) |
| POST /debates/{id}/start | 400, 406 (MANAGEMENT_PERMISSION_REQUIRED), 403 (DEBATE_STATE_INVALID) |
| POST /debates/{id}/end | 400, 409, 411 |
| POST /debates/{id}/cancel | 400, 409, 411 |

Detay: Swagger → Debate, Debate Session

Club modelinin, membership lifecycle'ının ve CLUB scope katılımının ayrıntıları için `12-clubs.md` dosyasına bakın.

---

## Voice Chat (LiveKit)

Debate canlı oturumunda sesli iletişim LiveKit SFU üzerinden gerçekleşir. Token + mic management REST uçlarından, gerçek ses trafiği LiveKit üzerinden akar.

### Token

`POST /debates/{id}/voice/token` → LiveKit JWT döner. canPublish izni role göre:
- CREATOR / MODERATOR → her zaman publish edebilir
- OBSERVER → başlangıçta publish edemez, moderator izniyle mic alır

### Mic Management

| Endpoint | Yetki | Açıklama |
|----------|-------|----------|
| POST /debates/{id}/mic/grant | CREATOR, MODERATOR | Belirli katılımcıya mic ver (tüm accepted katılımcılar) |
| POST /debates/{id}/mic/revoke | CREATOR, MODERATOR | Mic geri al (CREATOR/MODERATOR geri alınamaz) |
| POST /debates/{id}/mic/request | ACCEPTED | Mic talep et |
| POST /debates/{id}/mic/team | CREATOR, MODERATOR | Tüm FOR/AGAINST tarafına mic ver (OBSERVER dahil diğer taraf mute) |
| POST /debates/{id}/mic/mute-all | CREATOR, MODERATOR | Moderator dışındakilerin hepsini sustur |
| POST /debates/{id}/mic/grant-all | CREATOR, MODERATOR | Tüm katılımcılara mic ver (moderator dışı) |

Detay: Swagger → Voice Chat
