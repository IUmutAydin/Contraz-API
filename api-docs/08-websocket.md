# WebSocket (STOMP)

## Bağlantı

| Özellik | Değer |
|---------|-------|
| Endpoint | `/ws` (SockJS fallback) |
| Allowed origins | Configurable (default `localhost:3000`, `localhost:5173`) |
| Heartbeat | 30s/30s (SimpleBroker) |
| Auth | HTTP `Authorization: Bearer <token>` |

Detay: `WebSocketConfig.java`

## Auth

Token **HTTP handshake** sırasında gateway tarafından işlenir. Mobil/native istemci `/ws` upgrade isteğinde ve kullandığı her `/ws/**` SockJS transport isteğinde `Authorization: Bearer <token>` göndermelidir. Query parameter JWT desteklenmez; STOMP CONNECT frame'inde token gönderilmez.

```
Client ──HTTP Authorization Bearer──▶ Gateway ──/api/v1/ws──▶ debate-service
                            │
                 1. JWT validate
                 2. Header ekle: X-Gateway-Secret, X-User-Id, X-User-Email, X-User-Roles
                            │
                            ▼
          WebSocketHandshakeInterceptor (beforeHandshake)
                 3. Gateway secret doğrula
                 4. User header'ları → session attribute (userId, email, authorities)
                            │
                            ▼
          Client STOMP CONNECT frame gönderir
                            │
                            ▼
          AuthChannelInterceptor (preSend, CONNECT)
                 5. Session attribute → UserPrincipal
                 6. SecurityContext'e setle
                            │
                            ▼
          Tüm mesajlarda principal üzerinden kimlik bilinir
```

⚠️ Gateway secret eksikse veya user header'ları yoksa handshake **reddedilir**.

Native browser WebSocket ve SockJS API'leri handshake sırasında arbitrary `Authorization` header'ı göndermeyi desteklemez. Query token fallback'i de olmadığı için mevcut Bearer handshake kontratı mobil/native HTTP stack'leri içindir; browser SockJS desteği ayrı bir auth taşıma kararı gerektirir.

---

# SERVER-PUSH-ONLY MİMARİSİ (Önemli)

> **`@MessageMapping` YOKTUR.** Client STOMP üzerinden sunucuya HİÇBİR application message göndermez.
> `/app` prefix tanımlı ama **kullanılmıyor**.

- **Tüm yazma işlemleri REST ile yapılır** (chat send, vote, reaction, debate start vb.)
- Sunucu sonucu **WS ile broadcast eder** (server-push)
- Client sadece **SUBSCRIBE** yapar, mesaj alır
- Bu bir **tasarım kararıdır**, eksiklik değil

| İşlem | Client → Sunucu | Sunucu → Client (WS) |
|-------|----------------|---------------------|
| Chat mesajı | POST /debates/{id}/chat (REST) | CHAT_MESSAGE_SENT |
| Chat düzenle | PUT /debates/{id}/chat/{msgId} (REST) | CHAT_MESSAGE_EDITED |
| Chat sil | DELETE /debates/{id}/chat/{msgId} (REST) | CHAT_MESSAGE_DELETED |
| Argüman oluştur | POST /debates/{id}/argument (REST) | ARGUMENT_ADDED |
| Argüman düzenle | PUT /debates/{id}/argument/{argId} (REST) | ARGUMENT_UPDATED |
| Argüman sil | DELETE /debates/{id}/argument/{argId} (REST) | ARGUMENT_DELETED |
| Reaction ekle | POST /debates/{id}/argument/{argId}/react (REST) | REACTION_UPDATED |
| Reaction değiştir | PUT .../react (REST) | REACTION_UPDATED |
| Reaction sil | DELETE .../react (REST) | REACTION_UPDATED |
| Oy ver | POST /debates/{id}/vote (REST) | VOTE_CAST |
| Oylama aç | POST /debates/{id}/vote/open (REST) | VOTE_OPENED |
| Oylama kapat | POST /debates/{id}/vote/close (REST) | VOTE_CLOSED |
| Debate başlat | POST /debates/{id}/start (REST) | DEBATE_STARTED |
| Debate bitir | POST /debates/{id}/end (REST) | DEBATE_COMPLETED |
| Debate iptal | POST /debates/{id}/cancel (REST) | DEBATE_CANCELLED |
| Debate güncelle | PUT/PATCH /debates/{id} (REST) | DEBATE_UPDATED |
| Debate sil | DELETE /debates/{id} (REST) | DEBATE_DELETED |
| Debate deplete | (otomatik timer) | DEBATE_DEPLETED |
| Katıl | POST /debates/{id}/join (REST) | PARTICIPANT_JOINED |
| Davet | POST /debates/{id}/invite (REST) | PARTICIPANT_INVITED (user-specific) |
| Kabul | POST /debates/{id}/accept (REST) | PARTICIPANT_ACCEPTED |
| Onayla | POST /debates/{id}/approve/{userId} (REST) | PARTICIPANT_ACCEPTED |
| Reddet | POST /debates/{id}/decline (REST) | WS event yayınlanmaz |
| Ayrıl | POST /debates/{id}/leave (REST) | PARTICIPANT_LEFT |
| At | DELETE /debates/{id}/kick/{userId} (REST) | PARTICIPANT_KICKED |
| Mod ata | POST /debates/{id}/moderator/{userId} (REST) | PARTICIPANT_MODERATOR_ASSIGNED |
| Mod kaldır | DELETE /debates/{id}/moderator/{userId} (REST) | PARTICIPANT_MODERATOR_REMOVED |
| Taraf değiştir | PATCH /debates/{id}/side/{userId} (REST) | PARTICIPANT_SIDE_CHANGED |

## WsEnvelope Formatı

Her WS mesajı bu zarfa sarılır:

```
record WsEnvelope<T>(String event, Integer debateId, Instant timestamp, T data)
```

```json
{
  "event": "VOTE_CAST",
  "debateId": 42,
  "timestamp": "2026-06-13T10:15:30Z",
  "data": { ... }
}
```

## Event Sıralaması

Simple broker'da `preservePublishOrder=true` aktiftir. Sunucunun aynı client WebSocket session'ına gönderdiği mesajlar publish sırasıyla teslim edilir.

Bu ayar global bir iş sırası oluşturmaz. Eşzamanlı REST istekleri, farklı Kafka consumer group'ları, farklı client session'ları veya reconnect sırasında kaçırılan event'ler arasında toplam sıralama garantisi yoktur. `WsEnvelope` içinde `eventId`, aggregate version veya sequence alanı bulunmadığından client REST response ve WS event'lerini idempotent işleyip gerektiğinde güncel REST snapshot'ını yeniden çekmelidir.

## Subscription Kanalları

| Kanal | Tip | Amaç |
|-------|-----|------|
| `/topic/debate/{debateId}` | Broadcast | Debate'e abone olan herkese |
| `/user/queue/notifications` | User-specific | Authenticated kullanıcının bildirimleri |

Client user-specific bildirimler için her zaman `/user/queue/notifications` kanalına subscribe olur. Server `convertAndSendToUser(String.valueOf(userId), "/queue/notifications", payload)` çağrısıyla hedef kullanıcıyı seçer; client destination içine user ID yazmaz.

`/topic/debate/{debateId}` subscription'ı yalnız tam integer debate ID ile kabul edilir. Public debate okunabilir; invite-only debate için authenticated kullanıcının katılımcı olması gerekir. Eksik veya malformed destination, eksik principal ve erişim reddi subscription'ı durdurur.

Subscription allowlist yalnız `/topic/debate/{pozitifInteger}` ve `/user/queue/notifications` destination'larını içerir. `/topic/**` veya `/queue/**` wildcard'ları, diğer broker destination'ları ve broker'ın resolve ettiği `/queue/notifications-user...` adresleri client tarafından doğrudan kullanılamaz.

| Prefix | Anlamı |
|--------|--------|
| `/topic` | Broadcast (tüm aboneler) |
| `/user` | User-specific (tek kullanıcı) |
| `/app` | Kullanılmıyor (server-push mimarisi) |

## Event → Data Tipi Referansı

| Event | Kanal | data Tipi | Detay |
|-------|-------|-----------|-------|
| DEBATE_STARTED/COMPLETED/DEPLETED/CANCELLED | /topic/debate/{id} + accepted kullanıcılara /user/queue/notifications | WsSessionPayload | 02-debate-lifecycle.md |
| DEBATE_UPDATED/DELETED | /topic/debate/{id} | WsSessionPayload | 02-debate-lifecycle.md |
| PARTICIPANT_* | /topic/debate/{id} veya /user/queue/notifications | ParticipantResponse / WsNotification | 03-participant-flow.md |
| CHAT_MESSAGE_* | /topic/debate/{id} | ChatMessageResponse / Map | 04-interactions.md |
| ARGUMENT_* | /topic/debate/{id} | ArgumentResponse / Map | 04-interactions.md |
| REACTION_UPDATED | /topic/debate/{id} | ReactionSnapshot | 04-interactions.md |
| VOTE_OPENED/CAST/CLOSED | /topic/debate/{id} | Map / VoteCountResponse | 04-interactions.md |

## WS Payload Şemaları

### WsSessionPayload

| Alan | Tip |
|------|-----|
| `debateId` | Integer |
| `title` | String |
| `status` | String |
| `format` | String |
| `visibility` | String |
| `tags` | List\<String\ |
| `startedAt` | Instant |
| `endedAt` | Instant |

### WsNotification

| Alan | Tip |
|------|-----|
| `participantId` | Integer |
| `userId` | Integer |
| `firstName` | String |
| `lastName` | String |
| `userName` | String |
| `profilePictureId` | String |
| `side` | String |
| `role` | String |
| `status` | String |

### ReactionSnapshot

| Alan | Tip |
|------|-----|
| `argumentId` | String |
| `reactionCounts` | Map\<String,Integer\ |
| `userReaction` | String |

`userReaction`, işlemi yapan kullanıcının o argümana ait reaksiyonudur ve `null` olabilir. Event debate topic'ine broadcast edildiği için bu alan her subscriber'ın kendi reaksiyonu olarak yorumlanmamalıdır; kişi bazlı kesin görünüm için REST reaction cevabı esas alınmalıdır.

### ChatMessageResponse / ArgumentResponse

Chat ve argument oluşturma/düzenleme event'leri REST response ile aynı payload'u taşır. Her iki tipteki `replyTo` alanı parent UUID değil, `ReplyPreviewResponse` nesnesidir.

`ReplyPreviewResponse`: `id`, `user`, `side`, `content`, `createdAt`, `updatedAt`, `deleted`. Chat preview'ında `side=null` olur. Soft-delete edilmiş parent preview'ında yalnız `content` gizlenir; kullanıcı ve diğer metadata korunur. Fiziksel olarak bulunamayan parent için yalnız `id` ve `deleted=true` dönebilir.

## Presence

Presence (online/offline) WS **SUBSCRIBE/UNSUBSCRIBE** ile tetiklenir. Detay: `09-presence.md`.
