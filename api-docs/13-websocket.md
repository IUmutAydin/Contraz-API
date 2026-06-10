# WebSocket (STOMP)

Gerçek zamanlı iletişim. STOMP protokolü, SockJS fallback, event broadcast.

---

## Bağlantı

### Endpoint

```
wss://api.contraz.app/ws
```

SockJS fallback aynı endpoint'te çalışır.

### Auth

STOMP CONNECT frame'inde `Authorization` header'ı ile JWT gönderilir:

```
STOMP
Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456
```

**Flow:**

1. Client `/ws` endpoint'ine SockJS ile bağlanır
2. Gateway JWT'yi doğrular, `X-User-*` header'larını downstream'a iletir
3. `WebSocketHandshakeInterceptor` header'ları session attribute olarak kaydeder
4. `AuthChannelInterceptor` STOMP CONNECT'te session attribute'lardan `UserPrincipal` oluşturur ve SecurityContext'e set eder
5. Sonraki SUBSCRIBE/UNSUBSCRIBE işlemlerinde `principal` kullanılır

### Heartbeat

Her iki yönde **30 saniye** aralıkla heartbeat gönderilir.

---

## Subscribe Destinations

| Destination | Açıklama | Erişim |
|-------------|----------|--------|
| `/topic/debate/{id}` | Tartışma event broadcast | Auth kullanıcı |
| `/user/{userId}/queue/notifications` | Kullanıcıya özel bildirimler | Sahip kullanıcı |

### SUBSCRIBE → Presence

`/topic/debate/{id}` aboneliği otomatik olarak kullanıcıyı çevrimiçi yapar:

```
SUBSCRIBE /topic/debate/1
→ PresenceChannelInterceptor: userId=1, debateId=1 → setOnline(1, 1)
```

### UNSUBSCRIBE → Offline

Abonelikten çıkma veya bağlantı kesilmesi çevrimdışı yapar.

---

## Send Destinations

Şu anda REST üzerinden yapılan tüm yazma işlemleri WebSocket ile event olarak broadcast edilir. Client'tan STOMP SEND yapılmasına gerek yoktur.

---

## WsEnvelope Formatı

Tüm WebSocket mesajları standart zarf formatındadır:

```json
{
  "event": "VOTE_CAST",
  "debateId": 1,
  "timestamp": "2026-06-10T14:30:00Z",
  "data": { }
}
```

| Alan | Tür | Açıklama |
|------|-----|----------|
| `event` | string | Event türü (aşağıdaki tabloya bakın) |
| `debateId` | int | İlgili tartışma ID |
| `timestamp` | string | ISO 8601 zaman damgası |
| `data` | T | Event'e özel veri (generic) |

---

## Event Kataloğu

### Session Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `DEBATE_STARTED` | Creator tartışmayı başlatır | Tartışma canlı |
| `DEBATE_COMPLETED` | Creator tartışmayı bitirir | Tartışma tamamlandı |
| `DEBATE_CANCELLED` | Creator iptal eder | Tartışma iptal |
| `DEBATE_DEPLETED` | Son moderator 300s sonra çevrimdışı | Otomatik tükenme |
| `DEBATE_UPDATED` | Creator günceller | Tartışma bilgisi değişti |
| `DEBATE_DELETED` | Creator siler | Tartışma silindi |

### Participant Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `PARTICIPANT_JOINED` | Kullanıcı katılır | PUBLIC=auto-accept |
| `PARTICIPANT_ACCEPTED` | Davet/katılım kabul | INVITE_ONLY onay |
| `PARTICIPANT_INVITED` | Creator/Moderator davet eder | Davet gönderildi |
| `PARTICIPANT_JOIN_REQUESTED` | INVITE_ONLY'ye katılım isteği | Onay bekliyor |
| `PARTICIPANT_DECLINED` | Kullanıcı daveti reddeder | Davet reddedildi |
| `PARTICIPANT_LEFT` | Kullanıcı ayrılır | Kendi isteğiyle |
| `PARTICIPANT_KICKED` | Creator/Moderator atar | Atıldı |
| `PARTICIPANT_MODERATOR_ASSIGNED` | Creator moderator atar | Yeni moderator |
| `PARTICIPANT_MODERATOR_REMOVED` | Creator moderator kaldırır | Normal katılımcı |
| `PARTICIPANT_SIDE_CHANGED` | Creator/Moderator taraf değiştirir | Taraf güncellendi |

### Vote Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `VOTE_OPENED` | Creator/Moderator oylama açar | Oylama başladı |
| `VOTE_CAST` | Gözlemci oy verir | Yeni oy |
| `VOTE_CLOSED` | Creator/Moderator oylama kapatır | Oylama bitti |

### Argument Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `ARGUMENT_ADDED` | Katılımcı argüman yazar | Yeni argüman |
| `ARGUMENT_UPDATED` | Yazar argüman düzenler | Argüman güncellendi |
| `ARGUMENT_DELETED` | Yazar/Moderator siler | Argüman silindi |

### Reaction Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `REACTION_UPDATED` | Tepki ekleme/değiştirme/silme | Tepki sayıları güncellendi |

> Reaction event'leri tek bir `REACTION_UPDATED` olarak gönderilir. Data alanı tüm argümanın güncel tepki sayılarını içerir.

### Chat Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `CHAT_MESSAGE_SENT` | Katılımcı mesaj gönderir | Yeni mesaj |
| `CHAT_MESSAGE_EDITED` | Yazar mesaj düzenler | Mesaj güncellendi |
| `CHAT_MESSAGE_DELETED` | Yazar/Moderator siler | Mesaj silindi |

### File Event'leri

| Event | Tetikleyici | Açıklama |
|-------|------------|----------|
| `FILE_UPLOADED` | Dosya yükleme onaylanır | Yeni dosya |
| `FILE_DELETED` | Dosya silinir | Dosya kaldırıldı |

> File event'leri file-service'ten Kafka ile gelir, `FileWebSocketConsumer` tarafından broadcast edilir.

---

## Depletion Timer

Tartışmanın son creator veya moderator'u WebSocket bağlantısını kestiğinde otomatik tükenme timer'ı başlar:

```
Son creator/moderator DISCONNECT
  → Redis key: debate:deplete:{id} (TTL: 300 saniye)
  → 300s içinde没有人 reconnect ederse → DEBATE_DEPLETED
  → Yeniden bağlanırsa → timer iptal
```

| Parametre | Değer |
|-----------|-------|
| Grace period | 300 saniye (5 dakika) |
| Kontrol | Redis key expire listener |
| İptal koşulu | Herhangi bir creator/moderator çevrimiçi |

---

## JavaScript STOMP Client Örneği

```javascript
import { Client } from "@stomp/stompjs";
import SockJS from "sockjs-client";

const JWT = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwiZW1haWwiOiJhaG1ldEBleGFtcGxlLmNvbSIsImF1dGhvcml0aWVzIjpbIlJPTEVfVVNFUiJdLCJpYXQiOjE3MTgxMjM0NTYsImV4cCI6MTcxODEyNDM1Nn0.abc123def456";

const client = new Client({
  webSocketFactory: () => new SockJS("https://api.contraz.app/ws"),
  connectHeaders: {
    Authorization: `Bearer ${JWT}`
  },
  heartbeatIncoming: 30000,
  heartbeatOutgoing: 30000,
  reconnectDelay: 5000,
  onConnect: () => {
    client.subscribe("/topic/debate/1", (message) => {
      const envelope = JSON.parse(message.body);
      console.log(`[${envelope.event}]`, envelope.data);
    });
  },
  onStompError: (frame) => {
    console.error("STOMP error:", frame.body);
  }
});

client.activate();
```

---

## İlgili Dokümanlar

- [Kimlik Doğrulama](02-authentication.md) — WebSocket auth flow
- [Genel Bakış](01-overview.md) — Rate limit (30 istek/dk `/ws/**`)
- [Presence Endpoint'leri](12-endpoints-presence.md) — Çevrimiçi kullanıcı listesi
- [İş Kuralları](14-business-rules.md) — Depletion timer detayları
