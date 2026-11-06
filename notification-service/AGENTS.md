# AGENTS.md — notification-service

> Port: 8090 | Package: `com.founder.notificationservice` | DB: PostgreSQL (`notification_db`)

## Sorumluluk

- Kalıcı kişisel notification inbox'ının sahibi notification-service'tir.
- Notification verisi yalnızca bu servisin PostgreSQL veritabanında tutulur.
- User referansları plain `Integer` değerleridir; cross-service foreign key yoktur.
- Seçili `debate.events`, `social.events`, `club.events`, `moderation.events` ve `user.events` event'leri ayrı consumer group'larla inbox'a yazılır; moderation tarafında `MODERATION_USER_ACTION_APPLIED`, user tarafında kullanıcı lifecycle event'leri işlenir. Notification delivery outbox'ı Debezium üzerinden `notification.events` topic'ine akar ve WebSocket consumer'ı kişisel queue'ya yayınlar.

## Kurallar

- Downstream auth: `X-Gateway-Secret`, `X-User-Id` ve `X-User-Roles`; JWT/email header'ı parse edilmez.
- Controller repository'ye erişmez ve entity expose etmez.
- Request/response DTO'ları record, entity dönüşümleri MapStruct ile yapılır.
- PostgreSQL şeması Flyway ile yönetilir; `ddl-auto=validate` kullanılır.
- Soft delete `deleted=true` ile uygulanır.
- Inbox sorguları notification identity `id` üzerinden keyset cursor kullanır.
- `source_event_id` idempotency alanıdır; Kafka `__EventId__` header'ından okunur ve payload'a eklenmez.
- Debate, social, club, moderation ve user notification consumer group'ları sırasıyla `notification-debate-sync`, `notification-social-sync`, `notification-club-sync`, `notification-moderation-sync` ve `notification-user-sync` değerlerini kullanır. WebSocket delivery group'u `notification-websocket-sync` değerini kullanır.
- Club notification kapsamı join request, join request kararları, invite, moderator rol değişikliği ve kick olaylarıdır. Unkick ve Club profil lifecycle olayları inbox bildirimi üretmez; Club'a bağlı debate lifecycle bildirimleri debate event'lerindeki deduplicated recipient listesiyle işlenir.
- Participant source event'lerinde `userId` recipient veya subject olarak kullanılır; notification DTO'larında actor alanı üretilmez. Join-requested ve declined DTO'larında `userId`, subject participant ID'si olarak korunur.
- `aggregate_type` ve `aggregate_id` tutulmaz; client hedef bilgisini `notification_type` ve event data'sından üretir.
- `recipientUserIds` event'ten okunur, fakat notification payload'ına serialize edilmez.
- Unfollow/block/unblock event'leri notification kapsamı dışındadır ve inbox kaydı oluşturmaz.
- Seçili olmayan event'ler typed consumer'ın default handler'ında yok sayılır.
- `outbox_events` tablosu diğer servislerdeki Debezium EventRouter şemasını kullanır; `aggregateid` notification recipient key'idir.
- Notification WebSocket endpoint'i `/ws`, gateway dış route'u `/ws/notifications` ve izin verilen STOMP destination yalnızca `/user/queue/notifications` değeridir.
- WebSocket mesajı notification type'a özel event DTO'sunu tam taşır; recipient ve participant actor alanları dışarıda bırakılır, inbox state'i ve REST sync source of truth olmaya devam eder.
- Outbox temizliği `outbox-retention-hours` (1 saat) ve inbox fiziksel silmesi `notification-retention-days` (7 gün) üzerinden yapılandırılır; retention dışında kalan kayıtlar mevcut outbox cleanup scheduler tarafından fiziksel olarak purge edilir.
- Kodda yorum yok; log mesajları İngilizcedir.

## Dizin Yapısı

```text
com.founder.notificationservice/
├── config/
├── controller/notification/NotificationController.java
├── dto/response/notification/
├── entity/{BaseEntity.java,notification/,outbox/}
├── event/{club/,debate/,moderation/,notification/,participant/,social/,user/}
├── exception/{error/notification/,handler/}
│   ├── ExceptionResponse.java               ← Canonical error response record
│   ├── ErrorResponseFactory.java             ← Canonical response factory
│   └── ErrorResponseWriter.java              ← Security JSON response writer
├── kafka/
│   ├── consumer/{club/,debate/,moderation/,notification/,social/,user/}
│   ├── inbound/{club/,debate/,moderation/,participant/,social/,user/}
│   └── outbox/
├── mapper/{event/,notification/}
├── repository/{notification/,outbox/}
├── security/
├── service/notification/
└── websocket/{dto/,interceptor/,publisher/}
```

## Aşama 2 API

```text
GET    /notifications
GET    /notifications/sync?after=&before=
GET    /notifications/unread-count
PATCH  /notifications/{id}/read
POST   /notifications/read-all?through=
DELETE /notifications
DELETE /notifications/{id}
```

## Test Özeti

**79 test (45 unit [18 sınıf] + 34 IT [4 sınıf])** — 0 failure, 0 error. Kapsam; typed event mapping, Club/social/debate/moderation/user notification sync, idempotency, REST inbox ve WebSocket delivery akışlarını içerir.
