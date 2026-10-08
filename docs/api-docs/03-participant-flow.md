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
| leave | Kendisi (CREATOR hariç) |
| side change | CREATOR, MODERATOR |
| moderator ata/kaldır | CREATOR |

CREATOR kaldırılamaz. Kapasite: max 20 (observer hariç).

CLUB visibility'li debate'lerde club üyeliği ile debate participant lifecycle'ı ayrıdır. Accepted club member doğrudan accepted participant olur. Club'tan kicked veya accepted olmayan kullanıcı doğrudan katılamaz; join request gönderebilir veya creator/moderator tarafından invite edilebilir. Debate detayını accepted club member veya accepted debate participant okuyabilir; genel listeler açıktır.

## WS Event'leri

Participant değişiklikleri debate broadcast kanalında yayınlanır. Kişisel bildirimler notification-service WebSocket'inden gelir. Detay: 08-websocket.md ve 10-client-social-and-notifications.md

### Broadcast (`/topic/debate/{id}`)

Hepsi `ParticipantResponse` data tipi ile.

| Event | Tetikleyici REST |
|-------|-----------------|
| PARTICIPANT_JOINED | POST /debates/{id}/join |
| PARTICIPANT_ACCEPTED | POST /debates/{id}/accept veya /approve/{userId} |
| PARTICIPANT_LEFT | POST /debates/{id}/leave |
| PARTICIPANT_KICKED | DELETE /debates/{id}/kick/{userId} |
| PARTICIPANT_MODERATOR_ASSIGNED | POST /debates/{id}/moderator/{userId} |
| PARTICIPANT_MODERATOR_REMOVED | DELETE /debates/{id}/moderator/{userId} |
| PARTICIPANT_SIDE_CHANGED | PATCH /debates/{id}/side/{userId} |

`decline` işlemi participant durumunu günceller; debate oda topic'ine broadcast yapılmaz. Creator ve kabul edilmiş moderatörlere notification WebSocket'i üzerinden `PARTICIPANT_DECLINED` gönderilir.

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

**GET /debates/{id}/participants** — Spring Pageable
- Default: size=50, sort=createdAt,ASC
- Filtreler: status, role, side
- Response: `Page<ParticipantResponse>`

**GET /debates/{id}/participants/me** — authenticated kullanıcının `status`, `role` ve `side` bilgisini döner. Participant kaydı yoksa `204 No Content` döner.

## Error Codes

Açıklamalar → Detay: 07-error-codes.md

| Endpoint | Error Codes |
|----------|-------------|
| POST /debates/{id}/join | 400 (DEBATE_NOT_FOUND), 411 (PARTICIPANT_CONFLICT), 404 (DEBATE_CAPACITY_REACHED) |
| POST /debates/{id}/invite | 400, 406 (MANAGEMENT_PERMISSION_REQUIRED) |
| POST /debates/{id}/accept | 400 |
| POST /debates/{id}/approve/{userId} | 400, 409 |
| POST /debates/{id}/decline | 400 |
| POST /debates/{id}/leave | 400 |
| DELETE /debates/{id}/kick/{userId} | 400, 406, 416 (CREATOR_ROLE_PROTECTED) |
| POST /debates/{id}/moderator/{userId} | 400, 416, 405 (CREATOR_PERMISSION_REQUIRED) |
| DELETE /debates/{id}/moderator/{userId} | 400, 410, 412 |
| PATCH /debates/{id}/side/{userId} | 400, 409 |

CLUB visibility ve club membership hataları için `11-clubs.md` ve `07-error-codes.md` içindeki `423–427` aralığına bakın.

Detay: Swagger → Debate Participant
