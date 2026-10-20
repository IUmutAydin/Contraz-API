# WebSocket (STOMP)

Bu dosya debate-service'in oda WebSocket'ini anlatır. Kişisel notification bağlantısı ve event sözleşmeleri için `12-client-social-and-notifications.md` esas alınmalıdır.

## Bağlantı

| Özellik | Değer |
|---------|-------|
| Endpoint | `/ws/debate` (SockJS fallback) |
| Allowed origins | Configurable (default `localhost:3000`, `localhost:5173`) |
| Heartbeat | 30s/30s (SimpleBroker) |
| Auth | HTTP `Authorization: Bearer <token>` |

Detay: `WebSocketConfig.java`

## Auth

Token **HTTP handshake** sırasında gateway tarafından işlenir. Mobil/native istemci `/ws/debate` upgrade isteğinde ve kullandığı her `/ws/debate/**` SockJS transport isteğinde `Authorization: Bearer <token>` göndermelidir. Query parameter JWT desteklenmez; STOMP CONNECT frame'inde token gönderilmez.

```
Client ──HTTP Authorization Bearer──▶ Gateway ──/api/v1/ws/debate──▶ debate-service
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
| Debate bitir | POST /debates/{id}/end (REST) | DEBATE_COMPLETED |
| Debate iptal | POST /debates/{id}/cancel (REST) | DEBATE_CANCELLED |
| Debate güncelle | PUT/PATCH /debates/{id} (REST) | DEBATE_UPDATED |
| Debate sil | DELETE /debates/{id} (REST) | DEBATE_DELETED |
| Debate deplete | (otomatik timer) | DEBATE_DEPLETED |
| Katıl | POST /debates/{id}/join (REST) | PUBLIC: PARTICIPANT_JOINED; INVITE_ONLY: debate kanalında PARTICIPANT_JOIN_REQUESTED + kişisel notification |
| Davet | POST /debates/{id}/invite (REST) | Kişisel PARTICIPANT_INVITED |
| Kabul | POST /debates/{id}/accept (REST) | Oda: PARTICIPANT_ACCEPTED; ayrıca kişisel notification |
| Onayla | POST /debates/{id}/approve/{userId} (REST) | Oda: PARTICIPANT_ACCEPTED; ayrıca kişisel notification |
| Reddet | POST /debates/{id}/decline (REST) | Kişisel PARTICIPANT_DECLINED; oda broadcast'i yok |
| Ayrıl | POST /debates/{id}/leave (REST) | PARTICIPANT_LEFT + hedef kullanıcının server-side WS bağlantısı kapanır |
| At | DELETE /debates/{id}/kick/{userId} (REST) | PARTICIPANT_KICKED + hedef kullanıcının server-side WS bağlantısı kapanır |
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
| PARTICIPANT_JOINED/JOIN_REQUESTED/LEFT/UNKICKED | /topic/debate/{id} | ParticipantResponse | 07-participant-flow.md |
| PARTICIPANT_ACCEPTED/KICKED/MODERATOR_ASSIGNED/MODERATOR_REMOVED | /topic/debate/{id} | ParticipantResponse | Ayrıca hedef kullanıcıya personal notification gönderilebilir |
| PARTICIPANT_SIDE_CHANGED | /topic/debate/{id} | WsParticipantSideChangedPayload | `id`, `user`, `previousSide`, `side`, `role`, `status`; ayrıca hedef kullanıcıya personal notification gönderilir |
| PARTICIPANT_INVITED/DECLINED | `/ws/notifications` → `/user/queue/notifications` | Typed notification event | 12-client-social-and-notifications.md |
| CHAT_MESSAGE_* | /topic/debate/{id} | ChatMessageResponse / Map | 08-interactions.md |
| ARGUMENT_* | /topic/debate/{id} | ArgumentResponse / Map | 08-interactions.md |
| REACTION_UPDATED | /topic/debate/{id} | ReactionSnapshot | 08-interactions.md |
| VOTE_OPENED/CAST/CLOSED | /topic/debate/{id} | Map / VoteCountResponse | 08-interactions.md |
| MVP_VOTE_CAST/MVP_VOTE_CLOSED | /topic/debate/{id} | List<MvpVoteResult> | 08-interactions.md |

`PARTICIPANT_JOIN_REQUESTED` debate topic'inin broadcast event'idir. Client bu event'i yalnız creator veya moderator rolündeki katılımcılara göstermeli; diğer katılımcılar event'i yok saymalıdır. Notification event'inde kullanılan `recipientUserIds` debate WS payload'ına taşınmaz.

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

### ReactionSnapshot

| Alan | Tip |
|------|-----|
| `argumentId` | String |
| `reactionCounts` | Map\<String,Integer\ |
| `userReaction` | String |

`userReaction`, işlemi yapan kullanıcının o argümana ait reaksiyonudur ve `null` olabilir. Event debate topic'ine broadcast edildiği için bu alan her subscriber'ın kendi reaksiyonu olarak yorumlanmamalıdır; kişi bazlı kesin görünüm için REST reaction cevabı esas alınmalıdır.

## Server-side Bağlantı Kapatma

Leave ve kick işlemlerinde önce PostgreSQL participant durumu ve outbox kaydı commit edilir. Ardından WebSocket event'i yayınlanır ve session registry'deki güncel session hâlâ event'in ait olduğu debate'e bağlıysa hedef kullanıcının session'ı server tarafından kapatılır. Bu kapanış `SessionDisconnectEvent` üretir; participant zaten `LEFT` veya `KICKED` olduğu için disconnect grace timer'ı başlatılmaz. Kullanıcı bu sırada başka bir debate'e geçtiyse eski event yeni debate'teki session'ı kapatmaz.

### ChatMessageResponse / ArgumentResponse

Chat ve argument oluşturma/düzenleme event'leri REST response ile aynı payload'u taşır. Her iki tipteki `replyTo` alanı parent UUID değil, `ReplyPreviewResponse` nesnesidir.

`ReplyPreviewResponse`: `id`, `user`, `side`, `content`, `createdAt`, `updatedAt`, `deleted`. Chat preview'ında `side=null` olur. Soft-delete edilmiş parent preview'ında yalnız `content` gizlenir; kullanıcı ve diğer metadata korunur. Fiziksel olarak bulunamayan parent için yalnız `id` ve `deleted=true` dönebilir.

## Presence

Presence, `/topic/debate/{debateId}` SUBSCRIBE ve gerçek WS disconnect olaylarıyla tetiklenir. `UNSUBSCRIBE` tek başına offline anlamına gelmez; bağlantı kapandığında session ID doğrulanarak kullanıcı offline yapılır. Detay: `11-presence.md`.
