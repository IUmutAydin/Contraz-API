# WebSocket (STOMP)

Bu dosya debate-service'in oda WebSocket'ini anlatır. Kişisel notification bağlantısı ve event sözleşmeleri için `12-client-social-and-notifications.md` esas alınmalıdır.

## Bağlantı

| Özellik | Değer |
|---------|-------|
| Endpoint | `/ws/debate` (SockJS fallback) |
| Allowed origins | Configurable (default `localhost:3000`, `localhost:5173`, `localhost:*` pattern) |
| Heartbeat | 30s/30s (SimpleBroker) |
| Auth | HTTP `Authorization: Bearer <token>` |

Detay: `WebSocketConfig.java`

## Auth

Token **HTTP handshake** sırasında gateway tarafından işlenir. Mobil/native istemci `/ws/debate` upgrade isteğinde ve kullandığı her `/ws/debate/**` SockJS transport isteğinde `Authorization: Bearer <token>` göndermelidir. Query parameter JWT desteklenmez; STOMP CONNECT frame'inde token gönderilmez.

```
Client ──HTTP Authorization Bearer──▶ Gateway ──/api/v1/ws/debate──▶ debate-service
                            │
                 1. JWT validate
                 2. Header set: X-Gateway-Secret, X-User-Id, X-User-Roles
                    (client-supplied X-User-Email header'ı kaldırılır — gateway'den downstream'a e-posta header'ı hiç taşınmaz)
                            │
                            ▼
          WebSocketHandshakeInterceptor (beforeHandshake)
                 3. Gateway secret doğrula
                 4. X-User-Id ve X-User-Roles → session attribute (userId, authorities)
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

Handshake HTTP `401` dönerse response içindeki Gateway `AUTHENTICATION_REQUIRED` (`700`) veya `INVALID_TOKEN` (`701`) kodunu kullanın. Geçerli refresh token varsa access token'ı yenileyip bağlantıyı bir kez kurmayı deneyin; query parameter veya STOMP `CONNECT` token fallback'i eklemeyin. Reconnect sonrası oda state'ini ilgili REST detail/participant endpoint'leriyle reconcile edin. Ortak hata response biçimi için [01-error-codes.md](01-error-codes.md) dosyasına bakın.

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
| MVP oyu ver | POST /debates/{id}/mvp-vote (REST) | MVP_VOTE_CAST |
| Oylama aç | POST /debates/{id}/vote/open (REST) | VOTE_OPENED |
| Oylama kapat | POST /debates/{id}/vote/close (REST) | VOTE_CLOSED (team snapshot varsa) + MVP_VOTE_CLOSED (MVP snapshot varsa) |
| Debate başlat | POST /debates/{id}/start (REST) | DEBATE_STARTED |
| Debate bitir | POST /debates/{id}/end (REST) | DEBATE_COMPLETED; oylama OPEN ise önce VOTE_CLOSED (team snapshot varsa) + MVP_VOTE_CLOSED (MVP snapshot varsa) yayınlanır |
| Debate iptal | POST /debates/{id}/cancel (REST) | DEBATE_CANCELLED |
| Debate güncelle | PUT/PATCH /debates/{id} (REST) | DEBATE_UPDATED |
| Debate sil | DELETE /debates/{id} (REST) | DEBATE_DELETED |
| Debate deplete | (otomatik timer) | DEBATE_DEPLETED |
| Katıl | POST /debates/{id}/join (REST) | PUBLIC: PARTICIPANT_JOINED; INVITE_ONLY: PARTICIPANT_JOIN_REQUESTED; CLUB: accepted club member için PARTICIPANT_JOINED, diğer herkes için PARTICIPANT_JOIN_REQUESTED. Join request oda topic'ine ve creator/accepted moderator'ların kişisel notification kanalına gider. |
| Davet | POST /debates/{id}/invite (REST) | Kişisel PARTICIPANT_INVITED |
| Kabul | POST /debates/{id}/accept (REST) | Oda: PARTICIPANT_ACCEPTED; ayrıca kişisel notification |
| Onayla | POST /debates/{id}/approve/{userId} (REST) | Oda: PARTICIPANT_ACCEPTED; ayrıca kişisel notification |
| Reddet | POST /debates/{id}/decline (REST) | Kişisel PARTICIPANT_DECLINED; oda broadcast'i yok |
| Ayrıl | POST /debates/{id}/leave (REST) | PARTICIPANT_LEFT + hedef kullanıcının server-side WS bağlantısı kapanır |
| At | DELETE /debates/{id}/kick/{userId} (REST) | PARTICIPANT_KICKED + hedef kullanıcının server-side WS bağlantısı kapanır |
| Unkick | POST /debates/{id}/unkick/{userId} (REST) | Oda: PARTICIPANT_UNKICKED; kişisel notification gönderilmez |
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

Simple broker `preservePublishOrder=false` ile çalışır; sunucu bireysel client session'larına gönderdiği mesajlarda publish sırasını koruma garantisi vermez ve aynı session'a ardışık teslim edilen iki WS mesajı arası sıralama gözlemlenebilir şekilde değişebilir.

Bu ayar global bir iş sırası oluşturmaz. Eşzamanlı REST istekleri, farklı Kafka consumer group'ları, farklı client session'ları veya reconnect sırasında kaçırılan event'ler arasında toplam sıralama garantisi yoktur. `WsEnvelope` içinde `eventId`, aggregate version veya sequence alanı bulunmadığından client REST response ve WS event'lerini idempotent işleyip gerektiğinde güncel REST snapshot'ını yeniden çekmelidir; state'i WS event sırasına değil REST okumasına dayandırır.

## Subscription Kanalları

| Kanal | Tip | Amaç |
|-------|-----|------|
| `/topic/debate/{debateId}` | Broadcast | Debate'e abone olan herkese |

`/topic/debate/{debateId}` subscription'ı yalnız tam integer debate ID ile kabul edilir. Public ve CLUB scope debate okunabilir; invite-only debate için authenticated kullanıcının katılımcı olması gerekir. Club membership, CLUB scope debate'in read access kararını kısıtlamaz. Eksik veya malformed destination, eksik principal ve erişim reddi subscription'ı durdurur.

Subscription allowlist yalnız `/topic/debate/{pozitifInteger}` destination'ını içerir. `/topic/**`, `/queue/**` wildcard'ları ve diğer broker destination'ları client tarafından kullanılamaz.

| Prefix | Anlamı |
|--------|--------|
| `/topic` | Broadcast (tüm aboneler) |
| `/app` | Kullanılmıyor (server-push mimarisi) |

## Event → Data Tipi Referansı

| Event | Kanal | data Tipi | Detay |
|-------|-------|-----------|-------|
| DEBATE_STARTED/COMPLETED/DEPLETED/CANCELLED | /topic/debate/{id} | WsSessionPayload | 06-debate-lifecycle.md |
| DEBATE_UPDATED/DELETED | /topic/debate/{id} | WsSessionPayload | 06-debate-lifecycle.md |
| PARTICIPANT_JOINED/LEFT/UNKICKED | /topic/debate/{id} | ParticipantResponse | JOINED/LEFT/UNKICKED için kişisel notification oluşturulmaz; LEFT sonrası hedef WS session'ı kapatılır. |
| PARTICIPANT_JOIN_REQUESTED | Oda: /topic/debate/{id}; notification: `/ws/notifications` → `/user/queue/notifications` | ParticipantResponse; typed notification event | Creator ve accepted moderator'lar kişisel notification alır. |
| PARTICIPANT_ACCEPTED/KICKED/MODERATOR_ASSIGNED/MODERATOR_REMOVED | Oda: /topic/debate/{id}; notification: `/ws/notifications` → `/user/queue/notifications` | ParticipantResponse; typed notification event | Her event hedef kullanıcıya kişisel notification üretir; aynı event'in duplicate teslimi idempotency ile tekilleştirilir. KICKED sonrası hedef WS session'ı kapatılır. |
| PARTICIPANT_SIDE_CHANGED | Oda: /topic/debate/{id}; notification: `/ws/notifications` → `/user/queue/notifications` | ParticipantResponse; typed notification event | `previousSide` eski, `side` yeni taraftır; hedef kullanıcıya her event için kişisel notification üretilir. |
| PARTICIPANT_INVITED/DECLINED | `/ws/notifications` → `/user/queue/notifications` | Typed notification event | Oda broadcast'i yoktur. |
| CHAT_MESSAGE_* | /topic/debate/{id} | ChatMessageResponse / Map | 08-interactions.md |
| ARGUMENT_* | /topic/debate/{id} | ArgumentResponse / Map | 08-interactions.md |
| REACTION_UPDATED | /topic/debate/{id} | ReactionSnapshot | 08-interactions.md |
| VOTE_OPENED/CAST/CLOSED | /topic/debate/{id} | Map / VoteCountResponse | 08-interactions.md |
| MVP_VOTE_CAST/MVP_VOTE_CLOSED | /topic/debate/{id} | List<MvpVoteResult> | 08-interactions.md |

`PARTICIPANT_JOIN_REQUESTED` debate topic'inin broadcast event'idir. Client bu event'i yalnız creator veya moderator rolündeki katılımcılara göstermeli; diğer katılımcılar event'i yok saymalıdır. Club görünürlüğünde de accepted club member olmayan her kullanıcı (club üyesi olmayanlar dahil) join isteği oluşturur. Notification event'inde kullanılan `recipientUserIds` debate WS payload'ına taşınmaz.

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

### ParticipantResponse

| Alan | Tip | Açıklama |
|------|-----|----------|
| `id` | Integer | Participant kaydı |
| `user` | Object | `userId`, `firstName`, `lastName`, `userName`, `profilePictureId`; LEFT ve UNKICKED event'lerinde yalnız `userId` kaynağı taşınır, profil alanları `null` olabilir. |
| `previousSide` | `FOR`, `AGAINST`, `OBSERVER` veya null | Yalnız SIDE_CHANGED event'inde değişiklik öncesi taraf |
| `side` | `FOR`, `AGAINST`, `OBSERVER` | Event sonrası güncel taraf |
| `role` | `CREATOR`, `PARTICIPANT`, `MODERATOR` | Event sonrası güncel rol |
| `status` | `INVITED`, `JOIN_REQUESTED`, `ACCEPTED`, `DECLINED`, `KICKED`, `LEFT` | Event sonrası güncel participant durumu |

Katılımcı event'lerinin oda payload'ında `side`, `role` ve `status` güncel participant kaydından doldurulur. `PARTICIPANT_UNKICKED` için `status=LEFT`, `side=OBSERVER`; `role` kayıttaki güncel değerdir. `PARTICIPANT_LEFT` için `status=LEFT`, `side=OBSERVER`; creator ayrılmışsa `role=CREATOR` olarak korunur.

### ReactionSnapshot

| Alan | Tip |
|------|-----|
| `argumentId` | String |
| `reactionCounts` | Map\<String,Integer\ |
| `actorUserId` | Integer |
| `actorEmoji` | String (silmede `null`) |

`actorUserId` ve `actorEmoji`, bu reaksiyon işlemini gerçekleştiren kullanıcıyı ve kullandığı emojiyi tanımlar; payload'ta `userReaction` alanı yoktur. Event debate topic'ine broadcast edildiği için actor bilgisi her subscriber'ın kendi reaksiyonu olarak yorumlanmamalıdır; kişi bazlı kesin görünüm için REST reaction cevabı ve `ArgumentResponse.myReaction` (yalnız REST argument okumasında dolar) esas alınmalıdır.

## Server-side Bağlantı Kapatma

Leave ve kick işlemlerinde önce PostgreSQL participant durumu ve outbox kaydı commit edilir. Ardından WebSocket event'i yayınlanır ve session registry'deki güncel session hâlâ event'in ait olduğu debate'e bağlıysa hedef kullanıcının session'ı server tarafından kapatılır. Bu kapanış `SessionDisconnectEvent` üretir; participant zaten `LEFT` veya `KICKED` olduğu için disconnect grace timer'ı başlatılmaz. Kullanıcı bu sırada başka bir debate'e geçtiyse eski event yeni debate'teki session'ı kapatmaz.

### ChatMessageResponse / ArgumentResponse

Chat ve argument oluşturma/düzenleme event'leri REST response ile aynı payload'u taşır. Her iki tipteki `replyTo` alanı parent UUID değil, `ReplyPreviewResponse` nesnesidir. `ArgumentResponse.myReaction` WS payload'ında daima `null`'dur; alan yalnız `GET /debates/{id}/arguments` REST okumasında isteği yapan kullanıcının kendi tepkisiyle doldurulur.

`ReplyPreviewResponse`: `id`, `user`, `side`, `content`, `createdAt`, `updatedAt`, `deleted`. Chat preview'ında `side=null` olur. Soft-delete edilmiş parent preview'ında yalnız `content` gizlenir; kullanıcı ve diğer metadata korunur. Fiziksel olarak bulunamayan parent için yalnız `id` ve `deleted=true` dönebilir.

## Presence

Presence, `/topic/debate/{debateId}` SUBSCRIBE ve gerçek WS disconnect olaylarıyla tetiklenir. `UNSUBSCRIBE` tek başına offline anlamına gelmez; bağlantı kapandığında session ID doğrulanarak kullanıcı offline yapılır. Detay: `11-presence.md`.
