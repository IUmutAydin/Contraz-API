# Notification altyapısı — To-do

## Mevcut durum

- [x] Aşama 0 — mevcut canlı oda ve kişisel queue davranışı incelendi.
- [x] Aşama 0.5 — event contract'ları notification ihtiyacına göre normalize edildi.
- [ ] Aşama 1 — Debezium header akışının canlı connector E2E doğrulaması bekliyor.
- [x] Aşama 2 — notification-service inbox REST API'si tamamlandı.
- [x] Aşama 3 — debate ve user Kafka consumer'ları tamamlandı.
- [ ] Aşama 4 — client inbox ve sync entegrasyonu sıradaki iş.
- [x] Aşama 5 — notification delivery outbox ve notification WebSocket server-side akışı tamamlandı.

## Sabit kararlar

- Notification PostgreSQL'i inbox için source of truth'tur.
- Servisler arasında senkron REST veya başka servisin veritabanına erişim yoktur.
- Kafka event ID'si `__EventId__` header'ında taşınır; payload'a ve Mongo projection'larına eklenmez.
- Event tipi `__TypeId__` header'ından, Kafka key aggregate ID'den alınır.
- Idempotency anahtarı `(source_event_id, recipient_user_id)` değeridir.
- Notification sıralaması `id DESC`, pagination cursor'ı notification ID'sidir.
- `aggregate_type` ve `aggregate_id` notification tablosunda tutulmaz; hedef bilgisi `notification_type` ve payload'dan çıkarılır.
- Entity payload'ı JSONB/`JsonNode`, response payload'ı JSON nesnesidir.
- Participant event'lerinde actor yoktur. `PARTICIPANT_JOIN_REQUESTED` ve `PARTICIPANT_DECLINED` için `userId`, bildirimin subject participant ID'si olarak korunur. Actor yalnızca `USER_FOLLOWED` için `sourceUserId` olarak tutulur.
- Sosyal event'lerden yalnızca follow bildirimi üretilir. Unfollow, block ve unblock yok sayılır.
- WebSocket ve push bildirim kanalları inbox state'inin kaynağı değildir.
- Notification delivery outbox'ı diğer servislerle aynı `outbox_events` şemasını kullanır.
- Delivery outbox Kafka key'i `recipientUserId` değeridir; aynı kullanıcının event'leri aynı partition'da sıralanır.
- Kaynak notification kaydı ile delivery outbox kaydı aynı PostgreSQL transaction'ında oluşturulur.
- WebSocket mesajı notification type'a özel event DTO'sunu `data` alanında taşır; recipient ve Kafka teknik alanları gönderilmez.

## Bildirim mapping'i

| Event grubu | Recipient | Actor | Durum |
|---|---|---|---|
| `DEBATE_STARTED`, `DEBATE_COMPLETED`, `DEBATE_CANCELLED`, `DEBATE_DEPLETED` | `recipientUserIds` | Yok | Tamamlandı |
| `PARTICIPANT_INVITED`, `ACCEPTED`, `KICKED`, `MODERATOR_ASSIGNED`, `MODERATOR_REMOVED`, `SIDE_CHANGED` | `userId` | Yok | Tamamlandı |
| `PARTICIPANT_JOIN_REQUESTED`, `PARTICIPANT_DECLINED` | `recipientUserIds` | Yok | Tamamlandı |
| `USER_FOLLOWED` | `targetUserId` | `sourceUserId` | Tamamlandı |
| Unfollow, block, unblock ve diğer seçilmemiş event'ler | — | — | Yok sayılır |

Fan-out recipient listesi producer event payload'ında bulunur. Notification-service participant veya user listesini başka servisten çekmez. Recipient listesi payload'dan notification JSONB'sine yazılmaz.

## Tamamlanan backend işleri

- Notification PostgreSQL şeması, Flyway migration, entity ve unique constraint oluşturuldu.
- Recipient yetkilendirmeli inbox REST endpoint'leri tamamlandı:

```text
GET   /notifications
GET   /notifications/sync
GET   /notifications/unread-count
PATCH /notifications/{id}/read
POST  /notifications/read-all
DELETE /notifications
DELETE /notifications/{id}
```

- `before` ve `after` ID cursor'ları keyset pagination ile çalışır.
- Sync yalnızca okunmamış kayıtları, yeniden eskiye (`id DESC`) döndürür.
- `read-all?through=` ile bounded read işlemi desteklenir.
- Kafka consumer'ları ayrı group'larla çalışır:
  - `notification-debate-sync`
  - `notification-social-sync`
  - `notification-club-sync`
- Duplicate/replay event'leri unique constraint ve mevcut recipient sorgusuyla engellenir.
- Kafka hata akışı üç retry, iki saniye aralık ve DLT kullanır.
- Typed consumer dışında kalan event'ler notification üretmeden yok sayılır.
- Notification outbox topic'i `notification.events`, WebSocket consumer group'u `notification-websocket-sync` değerini kullanır.
- Gateway'de `/ws/notifications/**` notification-service'e, `/ws/debate/**` route'u debate-service'e gider.
- Notification delivery event'leri `DEBATE_STARTED`, `PARTICIPANT_INVITED`, `USER_FOLLOWED` gibi spesifik event type'ları ve type'a özel DTO'ları kullanır; genel `NotificationCreatedEvent.payload` kaldırılmıştır.
- Yedi günlük retention süresini aşan notification kayıtları mevcut outbox cleanup scheduler'ı tarafından fiziksel olarak temizlenir.

## Test durumu

- Unit test: **25/25**
  - MapStruct entity/response mapping
  - JSON payload mapping
  - batch recipient ve duplicate davranışı
  - follow actor/recipient mapping
  - outbox serialization ve recipient key
  - STOMP handshake, authentication, subscription authorization ve publisher
- Önceki REST integration test tabanı: **19/19**
- Önceki Kafka integration test tabanı: **20/20**
- Güncel integration test koşusu Docker daemon bulunamadığı için çalıştırılamadı.
  - Seçili tüm debate event mapping'leri
  - Follow, unfollow, block, unblock davranışı
  - Header event ID, fan-out ve replay idempotency
- Son commit: `7b734ab Align WebSocket notification contracts`

## Sıradaki aşama — Aşama 4: client inbox ve sync

- [ ] Client REST sync için `NotificationResponse`, WebSocket için event discriminator + type'a özel DTO kullanır.
- [ ] UI davranışı `event + data` üzerinden, REST inbox davranışı `category + notificationType + payload` üzerinden belirlenir.
- [ ] İlk açılışta `GET /notifications?before=&limit=` ile inbox alınır.
- [ ] Yeni veya kopma sonrası kayıtlar `GET /notifications/sync?after=&before=&limit=` ile tamamlanır.
- [ ] Client pagination cursor'ı, sync cursor'ı ve read state'i ayrı tutar.
- [ ] Kayıtlar server'dan gelen `id DESC` sırasıyla işlenir.
- [ ] Okunmuş kayıtlar sync endpoint'inden tekrar işlenmez.
- [ ] `PATCH /notifications/{id}/read`, `POST /notifications/read-all?through=` ve unread count akışları bağlanır.

Çıkış kriteri: WebSocket kapalıyken client inbox'ı REST ile doğru gösterir; reconnect sonrası eksik veya tekrar kayıt bırakmaz.

## Sonraki backend aşamaları

### Aşama 1 — Connector E2E doğrulaması

- [ ] Gerçek Debezium connector üzerinden `__TypeId__`, `__EventId__`, Kafka key ve JSON payload'ı doğrula.
- [ ] Consumer'ın gerçek connector mesajında source event ID'yi doğru sakladığını doğrula.

### Aşama 5 — Notification WebSocket

- [x] Gateway'e `/ws/notifications/**` route'u eklendi.
- [x] notification-service WebSocket endpoint'i ve downstream auth interceptor'ı eklendi.
- [x] Notification delivery outbox üzerinden `/user/queue/notifications` mesajı gönderiliyor.
- [x] Heartbeat ve authorization testleri eklendi.
- [ ] WebSocket kaybının REST sync ile client tarafında telafi edilmesini bağla.
- [ ] Gerçek Debezium connector ve tek instance dışındaki dağıtım akışını doğrula.

### Aşama 6 — Queue cutover

- [ ] Client release'inde `/ws/debate` ve `/ws/notifications` bağlantıları birlikte doğrulanır.
- [ ] Duplicate, gecikme ve kayıp metriklerini izle.
- [x] Debate-service kişisel queue broker'ı ve producer'ları kaldırıldı; kişisel notification akışı notification-service WS'e taşındı.
- [x] `/topic/debate/{id}` canlı oda akışı korundu.

### Aşama 8 — Push

- [ ] Device registration, token rotation ve device silme.
- [ ] Push provider'ları için ayrı delivery state/worker akışı.
- [ ] FCM/APNs adapter'ları.
- [ ] Retry, DLT, rate limit ve invalid token temizliği.
- [ ] Provider hatasının inbox kaydını etkilemediğini doğrula.

## Bu sürümün kapsamı dışında

- DM ve grup mesajlaşması
- Chat, argument, reaction ve her debate güncellemesi için bildirim üretimi
- İlk sürümde club notification event'leri
- Notification-service üzerinden canlı debate topic'lerinin taşınması
- Başka servis veritabanlarına erişim
