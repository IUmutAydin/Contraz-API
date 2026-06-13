# Presence

Online/offline takibi tamamen **WS-driven**'dır. REST heartbeat endpoint'i YOKTUR.

## REST

| Endpoint | Açıklama |
|----------|---------|
| GET /presence/online | Online kullanıcıların enriched listesi (profil + debate başlığı) |

Response her kullanıcı için: userId, profil bilgileri, currentDebate, debate başlığı.

## Mekanizma (WS)

Presence, STOMP SUBSCRIBE/UNSUBSCRIBE ile tetiklenir (Detay: 08-websocket.md).

| Aksiyon | Sonuç | Yakalayan |
|---------|-------|-----------|
| SUBSCRIBE `/topic/debate/{id}` | ONLINE + debateId kaydı | PresenceChannelInterceptor |
| UNSUBSCRIBE | OFFLINE | PresenceChannelInterceptor |
| WS Disconnect | OFFLINE | WebSocketDisconnectHandler |

Her SUBSCRIBE'da presence key yenilenir (TTL refresh).

## Redis Key'leri

| Key | Tip | TTL | Açıklama |
|-----|-----|-----|----------|
| `presence:user:{uid}` | Hash | 60s | lastSeen, status, currentDebate |
| `presence:online` | Set | 60s | Online userId set |

## Depletion Timer

Bir debate'de **son CREATOR veya MODERATOR** ayrıldığında (offline/leave/kick) 300 sn'lik timer başlar.

| Key | Tip | TTL | Açıklama |
|-----|-----|-----|----------|
| `debate:deplete:{debateId}` | String | 300s | Grace period timer |

- Timer dolunca debate otomatik **DEPLETED** → `DebateDepletionListener` (Redis key expire event)
- Süre içinde creator/moderator geri gelirse timer iptal edilir (online mod bulunduğunda expire atlanır)
- DEPLETED durumu yaşam döngüsünü etkiler → Detay: 02-debate-lifecycle.md

Detay: Swagger → Presence
