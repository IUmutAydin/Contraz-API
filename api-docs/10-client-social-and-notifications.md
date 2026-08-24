# Client Sync: Social Graph ve Notifications

Bu doküman client entegrasyonu için kısa çalışma notudur. REST endpoint'lerinin parametreleri ve response şemaları için Swagger'daki **Social Graph**, **User Profile** ve **Notifications** tag'leri esas alınmalıdır.

## 1. Social Graph

Client tarafında takip, takipten çıkma, takipçiyi kaldırma, block ve unblock akışları REST üzerinden yönetilir. Following, followers ve blocked listeleri sayfalı olarak tüketilmelidir; client tüm listeyi tek seferde varsaymamalıdır.

Public profil response'unda ilişki durumu artık `relationship` alanında gelir. Bu alan profil sahibinin requester ile ilişkisini `self`, `following`, `followedBy`, `blocking` ve `blockedBy` durumlarıyla verir. Profil ekranı ve kullanıcı kartları bu alanı local state üretmek yerine temel ilişki kaynağı olarak kullanmalıdır.

Block işlemi mevcut takip ilişkilerini iki yönde kaldırır. Başarılı block/unblock/follow/unfollow response'undan sonra ilgili profil veya liste state'i yenilenmelidir. Profil sahibi requester'ı blockladıysa profil response'u kısıtlı olabilir; bu durumda Swagger'daki profil şeması ve server davranışı esas alınmalıdır.

Sosyal event'lerden yalnızca follow işlemi notification üretir. Unfollow, block ve unblock için notification veya sosyal graph WebSocket state akışı beklenmemelidir.

## 2. Notifications

Notification inbox'ın source of truth'u REST API'dir. Client açılışta ve yeniden bağlantı sonrasında unread sync akışını çalıştırmalı, bildirimleri notification `id` değerine dayalı cursor ile takip etmelidir. Liste sırası yeniden eskiye doğrudur; `nextCursor` ve `hasMore` ile devam edilmelidir. Unread badge için REST unread-count sonucu kullanılmalıdır.

Read/delete işlemleri REST üzerinden yapılır. WebSocket mesajı alındığında local notification state'i güncellenebilir; ancak yalnızca WebSocket teslimine güvenilmemelidir. Aynı notification'ın tekrar gelmesine karşı client `notification.id` ile idempotent davranmalıdır.

### Notification WebSocket bağlantısı

Notification WebSocket'i mevcut debate WebSocket'inden ayrıdır:

| Amaç | Client bağlantısı |
|------|-------------------|
| Debate, chat, participant, vote ve presence | `/ws` |
| Personal notification delivery | `/ws/notifications` |

Client yeni bağlantıda gateway üzerindeki `/ws/notifications` adresini kullanır. Gateway bunu notification-service'in internal `/api/v1/ws` endpoint'ine yönlendirir. Mevcut `/ws` bağlantısı ve subscription'ları değişmez.

Bağlantı akışı:

1. HTTP WebSocket/SockJS handshake sırasında `Authorization: Bearer <access-token>` gönderilir.
2. STOMP `CONNECT` frame'i gönderilir; token query parameter veya STOMP header olarak tekrar gönderilmez.
3. Yalnızca `/user/queue/notifications` destination'ına subscribe olunur. Client destination içine user ID eklemez.
4. Server `NOTIFICATION_CREATED` event'ini `event`, `timestamp` ve `data` alanlarından oluşan envelope ile gönderir.
5. Reconnect sonrasında REST sync ile kaçırılan unread kayıtlar tamamlanır.

Notification WebSocket server-push-only'dir. Client application message göndermez; notification üretme, okundu işaretleme ve silme işlemleri REST üzerinden yapılır. WebSocket arka planda aktif değilse inbox çalışmaya devam eder.

FCM/APNs device push entegrasyonu bu aşamada yoktur. Client REST + WebSocket sync'i tamamlandıktan sonra device token kaydı ve background push akışı ayrı bir aşama olarak eklenmelidir.
