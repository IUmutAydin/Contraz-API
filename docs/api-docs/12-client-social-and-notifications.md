# Client Sync: Social Graph ve Notifications

Bu doküman client entegrasyonu için kısa çalışma notudur. REST endpoint'lerinin parametreleri ve response şemaları için Swagger'daki **Social Graph**, **User Profile** ve **Notifications** tag'leri esas alınmalıdır.

## 1. Social Graph

Client tarafında takip, takipten çıkma, takipçiyi kaldırma, block ve unblock akışları REST üzerinden yönetilir. Following, followers ve blocked listeleri sayfalı olarak tüketilmelidir; client tüm listeyi tek seferde varsaymamalıdır.

Public profil response'unda ilişki durumu artık `relationship` alanında gelir. Bu alan profil sahibinin requester ile ilişkisini `self`, `following`, `followedBy`, `blocking` ve `blockedBy` durumlarıyla verir. Profil ekranı ve kullanıcı kartları bu alanı local state üretmek yerine temel ilişki kaynağı olarak kullanmalıdır.

Public profil response'u ayrıca sayfalı `followers` ve `following` alanlarını taşır. `page` ve `size` query parametreleri iki listeye de uygulanır; restricted profil response'unda bu alanlar bulunmaz.

Block işlemi mevcut takip ilişkilerini iki yönde kaldırır. Başarılı block/unblock/follow/unfollow response'undan sonra ilgili profil veya liste state'i yenilenmelidir. Profil sahibi requester'ı blockladıysa profil response'u kısıtlı olabilir; bu durumda Swagger'daki profil şeması ve server davranışı esas alınmalıdır.

Sosyal event'lerden yalnızca follow işlemi notification üretir. Unfollow, block ve unblock için notification veya sosyal graph WebSocket state akışı beklenmemelidir.

## 2. Notifications

Notification inbox'ın source of truth'u REST API'dir. Client açılışta ve yeniden bağlantı sonrasında unread sync akışını çalıştırmalı, bildirimleri notification `id` değerine dayalı cursor ile takip etmelidir. Liste sırası yeniden eskiye doğrudur; `nextCursor` ve `hasMore` ile devam edilmelidir. Unread badge için REST unread-count sonucu kullanılmalıdır. Aktif debate room state'i notification inbox sync'inden yeniden kurulmaz; pending participant listesi room açılışında veya reconnect sonrasında debate participant REST endpoint'iyle reconcile edilir.

`GET /notifications`, `GET /notifications/sync` ve `PATCH /notifications/{id}/read` cevaplarında notification item'ları WebSocket ile aynı typed envelope formatını kullanır:

```json
{
  "event": "PARTICIPANT_JOIN_REQUESTED",
  "timestamp": "2026-08-25T10:00:00Z",
  "data": {
    "id": 42,
    "category": "DEBATE",
    "createdAt": "2026-08-25T10:00:00Z",
    "readAt": null,
    "participantId": 15,
    "userId": 27,
    "debateId": 8,
    "debateTitle": "..."
  }
}
```

`data` alanı genel bir map değildir; `event` değerine karşılık gelen somut notification DTO'sudur. Notification kimliği `data.id` alanındadır. Sayfalı REST response'unda `nextCursor` ve `hasMore` alanları envelope'ların dışında kalır.

Read/delete işlemleri REST üzerinden yapılır. WebSocket mesajı alındığında local notification state'i güncellenebilir; ancak yalnızca WebSocket teslimine güvenilmemelidir. Aynı notification'ın tekrar gelmesine karşı client `data.id` ile idempotent davranmalıdır.

### Notification WebSocket bağlantısı

Notification WebSocket'i mevcut debate WebSocket'inden ayrıdır:

| Amaç | Client bağlantısı |
|------|-------------------|
| Debate, chat, participant, vote ve presence | `/ws/debate` |
| Personal notification delivery | `/ws/notifications` |

Client debate akışında gateway üzerindeki `/ws/debate` adresini, personal notification akışında `/ws/notifications` adresini kullanır. Gateway bunları sırasıyla debate-service'in internal `/api/v1/ws/debate` ve notification-service'in internal `/api/v1/ws` endpoint'lerine yönlendirir.

Bağlantı akışı:

1. HTTP WebSocket/SockJS handshake sırasında `Authorization: Bearer <access-token>` gönderilir.
2. STOMP `CONNECT` frame'i gönderilir; token query parameter veya STOMP header olarak tekrar gönderilmez.
3. Yalnızca `/user/queue/notifications` destination'ına subscribe olunur. Client destination içine user ID eklemez.
4. Server notification type adını (`DEBATE_STARTED`, `PARTICIPANT_INVITED`, `USER_FOLLOWED` gibi) `event` alanında, ilgili somut notification event DTO'sunu `data` alanında gönderir.
5. Reconnect sonrasında REST sync ile kaçırılan unread kayıtlar tamamlanır.

Notification WS mesajı `{ event, timestamp, data }` zarfını kullanır. `data` alanı artık genel bir `payload` nesnesi değildir. Her event kendi DTO sözleşmesine sahiptir; tüm event'lerde notification `id`, `category`, `createdAt` ve `readAt` bulunur. `USER_FOLLOWED` ayrıca `actorUserId` ve takip eden kullanıcının snapshot alanlarını taşır. Debate event'leri debate snapshot'ını, participant event'leri event'e göre `participantId`, `debateId`, güncel `role`, `status`, `side` ve güvenli profil snapshot'ını taşır; recipient ID'leri gönderilmez. `PARTICIPANT_JOIN_REQUESTED` ve `PARTICIPANT_DECLINED` event'lerinde `userId`, bildirimin subject participant'ını belirtir; actor veya recipient listesi değildir.

| `event` grubu | Client data modeli |
|---|---|
| `DEBATE_STARTED`, `DEBATE_COMPLETED`, `DEBATE_CANCELLED`, `DEBATE_DEPLETED` | İlgili `Debate*NotificationEvent` modeli |
| `PARTICIPANT_INVITED`, `PARTICIPANT_ACCEPTED`, `PARTICIPANT_JOIN_REQUESTED`, `PARTICIPANT_DECLINED`, `PARTICIPANT_KICKED`, `PARTICIPANT_MODERATOR_ASSIGNED`, `PARTICIPANT_MODERATOR_REMOVED`, `PARTICIPANT_SIDE_CHANGED` | İlgili `Participant*NotificationEvent` modeli |
| `USER_FOLLOWED` | `UserFollowedNotificationEvent` modeli |
| `MODERATION_WARNING`, `MODERATION_TEMP_BAN`, `MODERATION_PERMANENT_BAN` | `ModerationNotificationEvent` modeli |

Client envelope'ı `event` alanına göre ayrıştırmalı ve `data` alanını ilgili union/DTO tipine dönüştürmelidir. Yeni bir notification type eklendiğinde yeni event modeli ve discriminator branch eklenir; mevcut modellerin genel map alanına bağımlılığı yoktur.

`PARTICIPANT_SIDE_CHANGED` bildiriminde `data.previousSide` değişiklikten önceki, `data.side` değişiklikten sonraki taraftır. `FOR`, `AGAINST` ve `OBSERVER` arasındaki geçişlerde bu alanlar aynı şekilde kullanılır. Eski bildirimlerde `previousSide` bulunmadığından `null` olabilir. Debate odası yayını da aynı iki taraf alanını taşır.

`PARTICIPANT_LEFT` ve `PARTICIPANT_UNKICKED` oda broadcast event'leridir; notification-service bu event'ler için kişisel notification üretmez. Unkick sonrası oda payload'ında `status=LEFT` ve `side=OBSERVER` bulunur.

Notification WebSocket server-push-only'dir. Client application message göndermez; notification üretme, okundu işaretleme ve silme işlemleri REST üzerinden yapılır. WebSocket arka planda aktif değilse inbox çalışmaya devam eder.

FCM/APNs device push entegrasyonu bu aşamada yoktur. Client REST + WebSocket sync'i tamamlandıktan sonra device token kaydı ve background push akışı ayrı bir aşama olarak eklenmelidir.

## 3. Club bildirimleri

Club management event'leri `club.events` topic'inden notification-service'e gelir ve kişisel inbox/WebSocket akışına aynı idempotency kurallarıyla yazılır.

| Event | Alıcı |
|-------|-------|
| `CLUB_MEMBER_INVITED` | Davet edilen kullanıcı |
| `CLUB_MEMBER_ACCEPTED` | Kabul edilen kullanıcı |
| `CLUB_MEMBER_JOIN_REQUESTED` | Club creator ve accepted moderator'lar |
| `CLUB_MEMBER_DECLINED` | Club creator ve accepted moderator'lar |
| `CLUB_MEMBER_KICKED` | Kicked edilen kullanıcı |
| `CLUB_MEMBER_MODERATOR_ASSIGNED` | Moderator yapılan kullanıcı |
| `CLUB_MEMBER_MODERATOR_REMOVED` | Moderator rolü kaldırılan kullanıcı |

`CLUB_MEMBER_UNKICKED`, `CLUB_MEMBER_JOINED` ve club profile create/update/delete event'leri notification consumer'ında notification oluşturmaz. Club profilinin okunması membership'den bağımsızdır; private club yalnız katılım akışını sınırlar. Club endpoint'leri ve debate CLUB scope kuralları için `05-clubs.md` esas alınmalıdır.

Club notification data'sı event'ten gelen club id/title, membership id, user snapshot, role/status ve event'e göre actor alanlarını taşır. `recipientUserIds` client payload'ına yazılmaz.

## 4. Client hata davranışı

Hata dallanmalarında symbolic `code` kullanın; sayısal `businessErrorCode` servis bağlamındaki ek referanstır. Geçersiz pagination/query için user-service `393 INVALID_PARAMETER` veya `394 INVALID_REQUEST`, notification-service `693 INVALID_PARAMETER`, `690 VALIDATION_ERROR` veya `694 INVALID_REQUEST` dönebilir. Ortak response ve auth/retry yaklaşımı [01-error-codes.md](01-error-codes.md) içindedir.

| İşlem | Domain hatası | Client davranışı |
|---|---|---|
| `POST /users/{id}/follow` | `USER_NOT_FOUND` (310), `SOCIAL_SELF_INTERACTION` (320), `SOCIAL_INTERACTION_BLOCKED` (321) | Hedef bulunmuyorsa profili yenileyin; self/blocked durumunda işlemi durdurup ilişki state'ini senkronlayın. |
| `DELETE /users/{id}/follow`, `DELETE /users/{id}/followers`, block/unblock | `SOCIAL_SELF_INTERACTION` (320); block için ayrıca `USER_NOT_FOUND` (310) | Self interaction'ı kullanıcı eylemine çevirmeyin; başarılı `204` sonrası profil ve liste state'ini yenileyin. |
| `PATCH /notifications/{id}/read`, `DELETE /notifications/{id}` | `NOTIFICATION_NOT_FOUND` (600) | Kayıt yoksa veya başka kullanıcının inbox'ına aitse local item'ı kaldırıp sync yapın. |
| `GET /notifications/sync` | `INVALID_REQUEST` (694) veya `VALIDATION_ERROR` (690) | `after < before` sırasını ve `limit` değerinin 1–50 olmasını sağlayıp sync'i düzeltin. |

Authenticated çağrılarda Gateway `700 AUTHENTICATION_REQUIRED`/`701 INVALID_TOKEN` veya notification-service `695 AUTHENTICATION_REQUIRED`/`696 ACCESS_DENIED` dönebilir. Token yenileme ve oturum kapatma kararı için ortak hata rehberini kullanın.
