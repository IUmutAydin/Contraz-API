# Presence

Online/offline takibi tamamen **WS-driven**'dır. Kullanıcı tek bir debate içinde bulunabildiği için presence kaydı tek bir `currentDebate` taşır.

## REST

| Endpoint | Açıklama |
|----------|---------|
| GET /presence/online | Online kullanıcıların enriched listesi (profil + debate başlığı) |

Response her kullanıcı için: `userId`, `firstName`, `lastName`, `userName`, `profilePictureId`, `debateId`, `debateTitle`.

Bu endpoint için presence'e özgü business error code yoktur. HTTP/auth veya parametre hatalarında ortak API hata sözleşmesini kullanın: [01-error-codes.md](01-error-codes.md).

## Mekanizma (WS)

Presence, STOMP SUBSCRIBE ve gerçek WS disconnect olaylarıyla tetiklenir (Detay: 10-websocket.md).

| Aksiyon | Sonuç | Yakalayan |
|---------|-------|-----------|
| SUBSCRIBE `/topic/debate/{id}` | ONLINE + `currentDebate` + STOMP `sessionId` kaydı | PresenceChannelInterceptor |
| WS Disconnect | Yalnızca event session ID'si mevcut session ID ile eşleşirse OFFLINE; kabul edilmiş creator dahil katılımcı için grace timer, creator/moderator kontrolü için depletion timer başlatılır | WebSocketDisconnectHandler |

Presence, Redis OM `CachedPresenceDocument` olarak saklanır: `userId`, `status`, `lastSeen`, `currentDebate`, `sessionId`. Presence kaydında TTL yoktur; bağlantı koptuğunda aynı session ID doğrulanarak `OFFLINE` yazılır. `UNSUBSCRIBE` tek başına kullanıcıyı offline yapmaz; gerçek bağlantı kapanışı `SessionDisconnectEvent` üzerinden işlenir.

Disconnect kararında participant rol/status bilgisi önce Redis participant cache'ten okunur; cache miss durumunda mevcut PG participant sorgusuna fallback yapılır. Creator/moderator adayları PG'den, online durumu ise Redis presence kaydından alınır. Redis cache kararın kalıcı kaynağı değildir.

## Depletion Timer

Bir debate'de **creator ve tüm moderatorlar offline** olduğunda 300 sn'lik debate depletion timer'ı başlar. Kabul edilmiş her katılımcı, creator dahil, için ayrıca kullanıcı bazlı 180 sn grace timer'ı başlar.

| Key | Tip | TTL | Açıklama |
|-----|-----|-----|----------|
| `debate:deplete:{debateId}` | String | 300s | Grace period timer |
| `debate:participant:grace:{debateId}:{userId}` | String | 180s | Kullanıcının odaya geri bağlanma süresi |

- Timer dolunca debate otomatik **DEPLETED** → `DebateDepletionListener` (Redis key expire event)
- Debate timer'ı expire olduğunda online creator/moderator varsa deplete işlemi atlanır.
- Kullanıcı grace timer'ı expire olduğunda yalnızca aynı debate'te online ise `LEFT` işlemi atlanır; kullanıcı başka debate'e geçmişse eski debate'teki participant kaydı ayrılır.
- Kullanıcı grace timer'ı dolunca kullanıcı hâlâ offline ise `ParticipantService.leave` çağrılır; PG participant güncellemesi ve `PARTICIPANT_LEFT` outbox kaydı aynı transaction içinde oluşturulur.
- `PARTICIPANT_LEFT` ve `PARTICIPANT_KICKED` event'leri işlendiğinde, session registry güncel session'ın event'teki debate'e bağlı olduğunu doğrularsa server-side WebSocket session'ı kapatılır; bağlantı kapanışı yeni bir participant/outbox işlemi üretmez. Kullanıcı başka debate'e geçtiyse eski event yeni session'ı kapatmaz. Creator ayrıldığında PG ve Mongo participant rolü `CREATOR` olarak korunur.
- DEPLETED durumu yaşam döngüsünü etkiler → Detay: 06-debate-lifecycle.md

Detay: Swagger → Presence
