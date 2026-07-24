# Presence

Online/offline takibi tamamen **WS-driven**'dır. REST heartbeat endpoint'i YOKTUR.

## REST

| Endpoint | Açıklama |
|----------|---------|
| GET /presence/online | Online kullanıcıların enriched listesi (profil + debate başlığı) |

Response her kullanıcı için: `userId`, `firstName`, `lastName`, `userName`, `profilePictureId`, `debateId`, `debateTitle`.

## Mekanizma (WS)

Presence, STOMP SUBSCRIBE/UNSUBSCRIBE ile tetiklenir (Detay: 08-websocket.md).

| Aksiyon | Sonuç | Yakalayan |
|---------|-------|-----------|
| SUBSCRIBE `/topic/debate/{id}` | ONLINE + debateId kaydı | PresenceChannelInterceptor |
| UNSUBSCRIBE | OFFLINE | PresenceChannelInterceptor |
| WS Disconnect | OFFLINE | WebSocketDisconnectHandler |

Presence, Redis OM `CachedPresenceDocument` olarak saklanır: `userId`, `status`, `lastSeen`, `currentDebate`. SUBSCRIBE sırasında `ONLINE`, UNSUBSCRIBE/disconnect sırasında `OFFLINE` yazılır. Mevcut WS akışında periyodik heartbeat veya subscribe ile yenilenen presence TTL'i yoktur.

## Depletion Timer

Bir debate'de **son CREATOR veya MODERATOR** ayrıldığında (offline/leave/kick) 300 sn'lik timer başlar.

| Key | Tip | TTL | Açıklama |
|-----|-----|-----|----------|
| `debate:deplete:{debateId}` | String | 300s | Grace period timer |

- Timer dolunca debate otomatik **DEPLETED** → `DebateDepletionListener` (Redis key expire event)
- Süre içinde creator/moderator geri gelirse timer iptal edilir (online mod bulunduğunda expire atlanır)
- DEPLETED durumu yaşam döngüsünü etkiler → Detay: 02-debate-lifecycle.md

Detay: Swagger → Presence
