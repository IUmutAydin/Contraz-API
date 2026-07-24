# Katılımcı Akışı

## State Flow

PUBLIC:      join ──▶ ACCEPTED
INVITE_ONLY: join ──▶ JOIN_REQUESTED ──▶ approve ──▶ ACCEPTED
             invite ──▶ INVITED ──▶ accept/decline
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

## WS Event'leri

İki kanal tipi: debate broadcast (herkese) ve user-specific (kişiye). Detay: 08-websocket.md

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

### User-Specific (`/user/queue/notifications`)

Client bu sabit kanala subscribe olur. Server hedef user ID ile `convertAndSendToUser` kullanır; client destination içine user ID eklemez.

Hepsi `WsNotification` data tipi ile.

| Event | Kim Alır |
|-------|---------|
| PARTICIPANT_INVITED | Davet edilen kullanıcı |
| PARTICIPANT_JOIN_REQUESTED | Creator + Moderator'lar |
| PARTICIPANT_ACCEPTED | Kabul edilen kullanıcı |
| PARTICIPANT_KICKED | Atılan kullanıcı |
| PARTICIPANT_MODERATOR_ASSIGNED | Atanan kullanıcı |
| PARTICIPANT_MODERATOR_REMOVED | Kaldırılan kullanıcı |
| PARTICIPANT_SIDE_CHANGED | Tarafı değiştirilen kullanıcı |

**WsNotification:** participantId, userId, firstName, lastName, userName, profilePictureId, side, role, status

`decline` işlemi participant durumunu günceller ancak mevcut consumer `PARTICIPANT_DECLINED` için WebSocket bildirimi yayınlamaz.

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
| POST /debates/{id}/join | 400 (DEBATE_NOT_FOUND), 408 (JOIN_REQUEST_ALREADY_PENDING), 413 (DEBATE_FULL) |
| POST /debates/{id}/invite | 400, 409 (NOT_CREATOR_OR_MODERATOR) |
| POST /debates/{id}/accept | 400 |
| POST /debates/{id}/approve/{userId} | 400, 409 |
| POST /debates/{id}/decline | 400 |
| POST /debates/{id}/leave | 400 |
| DELETE /debates/{id}/kick/{userId} | 400, 409, 410 (CANNOT_REMOVE_CREATOR_ROLE) |
| POST /debates/{id}/moderator/{userId} | 400, 410, 412 (NOT_CREATOR) |
| DELETE /debates/{id}/moderator/{userId} | 400, 410, 412 |
| PATCH /debates/{id}/side/{userId} | 400, 409 |

Detay: Swagger → Debate Participant
