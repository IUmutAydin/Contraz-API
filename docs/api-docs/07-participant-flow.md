# Katılımcı Akışı

## State Flow

PUBLIC:      join ──▶ ACCEPTED
INVITE_ONLY: join ──▶ JOIN_REQUESTED ──▶ approve ──▶ ACCEPTED
             invite ──▶ INVITED ──▶ accept/decline
CLUB:        accepted club member ──▶ ACCEPTED
             other user ──▶ JOIN_REQUESTED ──▶ approve ──▶ ACCEPTED
             leave ──▶ LEFT
             kick ──▶ KICKED

| İşlem | Yetki |
|--------|-------|
| join | Herkes |
| invite/approve | CREATOR, MODERATOR |
| accept/decline | Kendi |
| kick | CREATOR, MODERATOR |
| leave | Kendisi (CREATOR dahil) |
| side change | CREATOR, MODERATOR |
| moderator ata/kaldır | CREATOR |

CREATOR kicklenemez; kendisi ayrılabilir. Ayrılınca `status=LEFT` ve `side=OBSERVER` olur, `role=CREATOR` korunur. Kapasite: `maxParticipants` 2–200 aralığındadır (varsayılan 200) ve odadaki toplam kişiyi — creator, moderatör, debater ve observer dahil — sayar.

CLUB visibility'li debate'lerde club üyeliği ile debate participant lifecycle'ı ayrıdır. Accepted club member doğrudan accepted participant olur. Club'tan kicked veya accepted olmayan kullanıcı doğrudan katılamaz; join request gönderebilir veya creator/moderator tarafından invite edilebilir. Debate detayını accepted club member veya accepted debate participant okuyabilir; genel listeler açıktır.

## WS Event'leri

Participant değişiklikleri debate broadcast kanalında yayınlanır. Kişisel bildirimler notification-service WebSocket'inden gelir. Detay: 10-websocket.md ve 12-client-social-and-notifications.md

### Broadcast (`/topic/debate/{id}`)

Tüm oda katılımcı event'leri `ParticipantResponse` data tipi ile yayınlanır. Payload `id`, `user`, `side`, `role` ve `status` alanlarını taşır; `PARTICIPANT_SIDE_CHANGED` ayrıca `previousSide` taşır. `previousSide` eski, `side` yeni taraftır; `OBSERVER` geçişleri de aynı kurala tabidir. `LEFT` ve `UNKICKED` payload'larında user profil snapshot'ı kaynağı yoktur; `user.userId` ve güncel side/role/status gönderilir, profil alanları `null` olabilir.

| Event | Tetikleyici REST |
|-------|-----------------|
| PARTICIPANT_JOINED | POST /debates/{id}/join |
| PARTICIPANT_JOIN_REQUESTED | POST /debates/{id}/join |
| PARTICIPANT_ACCEPTED | POST /debates/{id}/accept veya /approve/{userId} |
| PARTICIPANT_LEFT | POST /debates/{id}/leave |
| PARTICIPANT_KICKED | DELETE /debates/{id}/kick/{userId} |
| PARTICIPANT_UNKICKED | POST /debates/{id}/unkick/{userId} |
| PARTICIPANT_MODERATOR_ASSIGNED | POST /debates/{id}/moderator/{userId} |
| PARTICIPANT_MODERATOR_REMOVED | DELETE /debates/{id}/moderator/{userId} |
| PARTICIPANT_SIDE_CHANGED | PATCH /debates/{id}/side/{userId} |

`decline` işlemi participant durumunu günceller; debate oda topic'ine broadcast yapılmaz. Creator ve kabul edilmiş moderatörlere notification WebSocket'i üzerinden `PARTICIPANT_DECLINED` gönderilir.

`PARTICIPANT_UNKICKED` payload'ında `status=LEFT` ve `side=OBSERVER` olur; `role` participant kaydındaki güncel değerdir. Kick akışında moderator rolü `PARTICIPANT`'a düşürüldüğü için moderator olarak kicklenmiş kullanıcının unkick event'inde de `role=PARTICIPANT` gönderilir. Unkick kişisel notification üretmez.

### Kişisel notification (`/ws/notifications` → `/user/queue/notifications`)

| Event | Alıcı |
|-------|-------|
| PARTICIPANT_INVITED | Davet edilen kullanıcı |
| PARTICIPANT_JOIN_REQUESTED | Creator ve kabul edilmiş moderatörler |
| PARTICIPANT_DECLINED | Creator ve kabul edilmiş moderatörler |
| PARTICIPANT_ACCEPTED | Kabul edilen kullanıcı |
| PARTICIPANT_KICKED | Kicked edilen kullanıcı |
| PARTICIPANT_MODERATOR_ASSIGNED/REMOVED | İlgili kullanıcı |
| PARTICIPANT_SIDE_CHANGED | İlgili kullanıcı |

`PARTICIPANT_JOIN_REQUESTED` ve `PARTICIPANT_DECLINED` data'sındaki `userId`, ilgili participant'ın subject ID'sidir. `recipientUserIds` client'a gönderilmez.

Aktif room shell pending participant listesini canlı notification WebSocket event'leriyle günceller. Room açılışında veya reconnect sonrasında güncel liste `GET /debates/{id}/participants?status=JOIN_REQUESTED` üzerinden alınır; notification inbox sync geçmiş event'leri room state'i yeniden kurmak için kullanılmaz.

## Listeleme

| Endpoint | Pagination | Kaynak |
|----------|-----------|--------|
| GET /debates/{id}/participants | Page-based (Pageable) | MongoDB |
| GET /debates/{id}/participants/me | YOK | PostgreSQL |
| GET /debates/{id}/participants/invite-search | Page-based (Pageable) | MongoDB user profile + PostgreSQL participant durumu |

**GET /debates/{id}/participants** — Spring Pageable
- Default: size=50, sort=createdAt,ASC
- Filtreler: `status`, `role`, `side`; `role` tekrarlanarak birden fazla rol birlikte seçilebilir (ör. `?role=CREATOR&role=MODERATOR`), eşleşmeler OR mantığıyla birleştirilir
- Response: `Page<ParticipantResponse>`

**GET /debates/{id}/participants/me** — authenticated kullanıcının `status`, `role` ve `side` bilgisini döner. Participant kaydı yoksa `204 No Content` döner.

**GET /debates/{id}/participants/invite-search?query={query}** — yalnız creator veya moderator erişebilir. `query` 2–50 karakter olmalı; aktif ve enabled MongoDB user profile projection'ında username, ad, soyad veya tam ada göre case-insensitive içerik araması yapılır. Sonuçlar `page`, `size` ve `sort` ile sayfalanır; varsayılan sayfa boyutu 20, üst sınır 50'dir. Aynı debate'te participant kaydı olmayan veya durumu `LEFT` olan kullanıcılar listelenir; `JOIN_REQUESTED`, `INVITED`, `ACCEPTED`, `DECLINED` ve `KICKED` durumları çıkarılır. Creator veya requester ile block ilişkisi bulunan kullanıcılar da çıkarılır. Profil verisi Kafka projection'ından geldiği için arama güncelliği event işleme gecikmesine bağlıdır.

## Error Codes

Tablo endpoint'e özgü domain hatalarını listeler. Invalid body/query/path için debate-service `490 VALIDATION_ERROR` veya `493 INVALID_PARAMETER`; Gateway auth için `700 AUTHENTICATION_REQUIRED`/`701 INVALID_TOKEN` gelebilir. Client kararını `code` alanıyla vermelidir. Tam katalog: [01-error-codes.md](01-error-codes.md).

| Endpoint | Error Codes |
|----------|-------------|
| GET `/debates/{id}/participants` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN` |
| GET `/debates/{id}/participants/me` | `400 DEBATE_NOT_FOUND`; participant kaydı yoksa hata değil `204 No Content` |
| GET `/debates/{id}/participants/invite-search` | `400 DEBATE_NOT_FOUND`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `417 INVITATION_NOT_ALLOWED` |
| POST `/debates/{id}/join` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN`, `403 DEBATE_STATE_INVALID`, `404 DEBATE_CAPACITY_REACHED`, `411 PARTICIPANT_CONFLICT`, `412 PARTICIPANT_KICKED`, `422 CLUB_SCOPE_INVALID` |
| POST `/debates/{id}/invite` | `400 DEBATE_NOT_FOUND`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `411 PARTICIPANT_CONFLICT`, `412 PARTICIPANT_KICKED`, `417 INVITATION_NOT_ALLOWED` |
| POST `/debates/{id}/accept` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN`, `410 PARTICIPATION_REQUIRED`, `414 PARTICIPANT_STATE_INVALID` |
| POST `/debates/{id}/approve/{userId}` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `414 PARTICIPANT_STATE_INVALID` |
| POST `/debates/{id}/decline` | `410 PARTICIPATION_REQUIRED` |
| POST `/debates/{id}/leave` | `410 PARTICIPATION_REQUIRED` yalnız LIVE/SCHEDULED debate içindeki participant kontrolünde; diğer durumda işlem no-op ve `200` döner |
| DELETE `/debates/{id}/kick/{userId}` | `400 DEBATE_NOT_FOUND`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `416 CREATOR_ROLE_PROTECTED` |
| POST `/debates/{id}/unkick/{userId}` | `400 DEBATE_NOT_FOUND`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `413 PARTICIPANT_NOT_KICKED` |
| POST `/debates/{id}/moderator/{userId}` | `400 DEBATE_NOT_FOUND`, `405 CREATOR_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `414 PARTICIPANT_STATE_INVALID` |
| DELETE `/debates/{id}/moderator/{userId}` | `400 DEBATE_NOT_FOUND`, `405 CREATOR_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `414 PARTICIPANT_STATE_INVALID` |
| PATCH `/debates/{id}/side/{userId}` | `400 DEBATE_NOT_FOUND`, `404 DEBATE_CAPACITY_REACHED`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `414 PARTICIPANT_STATE_INVALID` |

CLUB visibility ve club membership hataları için `05-clubs.md` ile `01-error-codes.md` içindeki user-service `330–333` ve debate-service `420–423` kodlarına bakın.

Detay: Swagger → Debate Participant
