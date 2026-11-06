# Etkileşimler

## Mimari: REST Yazar, WS Yayınlar

**Tüm yazma işlemleri REST ile yapılır. Sunucu sonucu WS ile broadcast eder.**

Client STOMP üzerinden sunucuya hiçbir mesaj göndermez — **server-push-only** mimarisi. Bir REST isteği başarılı olunca sunucu `/topic/debate/{id}` kanalına event yazar, tüm aboneler güncellenir.

WS protokol detayı (CONNECT, SUBSCRIBE, envelope): `10-websocket.md`

## Yetki Matrisleri

### Chat

| İşlem | Yetki |
|-------|-------|
| send | ACCEPTED (OBSERVER dahil) |
| edit / delete | Mesaj sahibi |

### Argument

| İşlem | Yetki |
|-------|-------|
| create | ACCEPTED + LIVE taraf |
| edit / delete | Argüman sahibi |

### Reaction

| İşlem | Yetki |
|-------|-------|
| add / change / remove | Authenticated kullanıcı (kendi reaksiyonu) |

Bir argüman için tek reaksiyon: add → change → remove.

Mevcut Redis-first write yolu debate, argument veya participant varlığını doğrulamaz. Read endpoint'i ise debate erişim kontrolü uygular.

## Metin alanı ve yanıt sınırları

| Alan | Endpoint'ler | Üst sınır |
|------|-------------|-----------|
| Chat `content` | Chat oluşturma ve düzenleme | 200 karakter |
| Argument `content` | Argument oluşturma ve düzenleme | 500 karakter |
| `replyTo` | Chat ve argument oluşturma | En fazla 36 karakter; UUID biçiminde |

Chat ve argument metinleri boş olamaz. İstemci ilgili metin alanında aynı üst sınırı uygulamalı; kısa, tek fikirli mesajları destekleyen çok satırlı alan ve karakter sayacı kullanmalıdır. `replyTo` opsiyoneldir; parent kimliğini UUID string olarak gönderin. Parent'ın aynı debate içinde ve silinmemiş olması ayrıca sunucuda kontrol edilir.

### Vote

| İşlem | Yetki |
|-------|-------|
| team vote (`/vote`) | side=OBSERVER + status=ACCEPTED |
| MVP vote (`/mvp-vote`) | side bağımsız, status=ACCEPTED |
| open / close | CREATOR, MODERATOR |

Team vote ve MVP vote aynı debate içinde birlikte kullanılabilir; aggregation'ları birbirinden bağımsızdır. Her iki tipte de debate LIVE ve oylama OPEN olmalıdır. Kullanıcı kendi oyunu değiştirebilir.

- Team vote yalnız `OBSERVER` tarafındaki accepted participant'lar tarafından kullanılır ve `FOR`/`AGAINST` seçilir.
- MVP vote side kısıtı olmadan accepted participant'lar tarafından kullanılır. Oy verilen aday başka bir accepted participant olmalıdır; kullanıcı kendisine oy veremez.
- MVP vote'ta aynı voter yeni bir aday gönderirse önceki oyu değiştirilir.

## Vote REST Akışı

Tüm vote yazma endpoint'leri `200 OK` ve boş body döner. Güncel sonuç REST response'undan değil, aşağıdaki sonuç endpoint'lerinden veya WebSocket snapshot event'lerinden alınmalıdır.

### Oylamayı açma

`POST /debates/{id}/vote/open`

İstek gövdesi isteğe bağlıdır:

```json
{
  "durationSeconds": 60
}
```

`durationSeconds` gönderilmezse geri sayım olmadan oylama açılır. Yalnız debate creator'ı veya moderator oylamayı açabilir. Oylama LIVE debate üzerinde açılır.

### Team vote

`POST /debates/{id}/vote`

```json
{
  "side": "FOR"
}
```

`side` yalnız `FOR` veya `AGAINST` olabilir. Team vote toplamı MVP vote'lardan bağımsızdır.

### MVP vote

`POST /debates/{id}/mvp-vote`

```json
{
  "candidateId": 42
}
```

`candidateId`, aynı debate içindeki accepted participant'ın user ID'sidir. Voter kendisini seçemez. Aynı voter endpoint'i tekrar çağırarak adayını değiştirebilir.

### Oylamayı kapatma

`POST /debates/{id}/vote/close`

Yalnız creator veya moderator çağırabilir. Kapatma sırasında Redis'teki güncel team ve MVP snapshot'ları alınır; team sonucu ve varsa MVP sonuç listesi `DebateOutcome` içine yazılır. PostgreSQL üzerinde sonradan vote log aggregation yapılmaz.

### Team vote sonucu

`GET /debates/{id}/votes` → `VoteCountResponse`

```json
{
  "forVotes": 14,
  "againstVotes": 10,
  "totalVotes": 24,
  "voteStatus": "OPEN",
  "voteEndsAt": "2026-07-01T19:00:00Z"
}
```

Debate `LIVE` ise sonuç Redis snapshot'ından döner. Debate tamamlandıktan sonra sonuç `DebateOutcome` içindeki `forVotes`, `againstVotes` ve `totalVotesCast` alanlarından döner; bu durumda `voteStatus` ve `voteEndsAt` null olabilir. `totalVotes`, team vote toplamıdır ve MVP vote sayısını içermez.

### MVP vote sonucu

`GET /debates/{id}/mvp-votes` → `List<MvpVoteResult>`

```json
[
  {
    "userId": 42,
    "userName": "alice",
    "profilePictureId": "pp-42",
    "voteCount": 7
  },
  {
    "userId": 57,
    "userName": "bob",
    "profilePictureId": null,
    "voteCount": 4
  }
]
```

Liste oy sayısına göre azalan sıralanır; eşitlikte `userId` artan sıralama kullanılır. Bu liste ham voter log'larını değil, aday bazlı vote aggregation'ını döner. `LIVE` debate'te kaynak Redis'tir. Debate tamamlandıktan sonra aynı liste `DebateOutcome.mvpVotes` JSONB alanından döner. MVP oyu yoksa endpoint boş liste döner.

`GET /debates/{id}` cevabındaki `outcome` alanı da aynı MVP listesini `outcome.mvpVotes` içinde taşır. `outcome` içindeki `totalVotesCast`, `forVotes`, `againstVotes` ve `resultType` team vote sonucuna aittir; `mvpVotes` bunlardan bağımsızdır. Debate canlıyken detail cevabındaki `outcome.mvpVotes` Redis snapshot'ı ile güncellenebilir. Debate tamamlandığında MVP oylaması kullanılmadıysa `mvpVotes` null olabilir; buna karşılık MVP sonuç endpoint'i boş liste döndürür.

Tamamlanmış debate detail örneği:

```json
{
  "status": "COMPLETED",
  "outcome": {
    "winningSide": "FOR",
    "resultType": "WINNER",
    "totalVotesCast": 24,
    "forVotes": 14,
    "againstVotes": 10,
    "decidedAt": "2026-07-01T19:00:05Z",
    "mvpVotes": [
      {
        "userId": 42,
        "userName": "alice",
        "profilePictureId": "pp-42",
        "voteCount": 7
      }
    ]
  }
}
```

### End ve cancel koşulları

- `POST /debates/{id}/end`: yalnız `LIVE` debate'i bitirir ve creator/moderator çağırabilir. `voteStatus=OPEN` ise oylamayı mevcut closeVote akışıyla otomatik kapatır (Redis snapshot; yoksa PG fallback); `VOTE_CLOSED` ardından `DEBATE_COMPLETED` yayınlanır. Kapatılmış veya hiç açılmamış oylamada end devam eder.
- `POST /debates/{id}/cancel`: yalnız `SCHEDULED` debate için geçerlidir ve creator/moderator çağırabilir. `DRAFT`, `LIVE`, `COMPLETED`, `CANCELLED` veya `DEPLETED` durumlarında `400` (`DEBATE_STATE_INVALID`) döner. Cancel, `DebateOutcome` oluşturmaz; `/votes` sıfır sayımlı response, `/mvp-votes` ise boş liste döndürür.
- `DEPLETED`, son creator/moderator ayrıldıktan sonra çalışan otomatik orphan-room temizliğidir; client tarafından çağrılmaz ve manuel vote close yerine geçmez.

## WS Event'leri

Tüm event'ler `/topic/debate/{id}` kanalına yayınlanır.

### Chat

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `CHAT_MESSAGE_SENT` | POST /debates/{id}/chat | ChatMessageResponse |
| `CHAT_MESSAGE_EDITED` | PUT /debates/{id}/chat/{msgId} | ChatMessageResponse |
| `CHAT_MESSAGE_DELETED` | DELETE /debates/{id}/chat/{msgId} | Map(messageId, deletedBy) |

### Argument

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `ARGUMENT_ADDED` | POST /debates/{id}/argument | ArgumentResponse |
| `ARGUMENT_UPDATED` | PUT /debates/{id}/argument/{argId} | ArgumentResponse |
| `ARGUMENT_DELETED` | DELETE /debates/{id}/argument/{argId} | Map(argumentId, deletedBy) |

### Reply Preview

Chat ve argument create request'lerinde `replyTo` parent UUID olarak gönderilir. REST response ve WebSocket event payload'larında `replyTo`, parent içeriğin güncel preview nesnesidir:

| Alan | Açıklama |
|------|----------|
| `id` | Parent mesaj veya argument UUID |
| `user` | Parent içeriğin yazarı |
| `side` | Argument tarafı; chat için `null` |
| `content` | Parent içerik |
| `createdAt` | Oluşturulma zamanı |
| `updatedAt` | Son düzenlenme zamanı |
| `deleted` | Parent içeriğin silinme durumu |

Yeni reply oluşturulurken parent aynı debate içinde bulunmalı ve silinmemiş olmalıdır. Liste cevaplarında soft-delete edilmiş parent'ın yalnız `content` alanı gizlenir; `id`, `user`, `side`, `createdAt`, `updatedAt` ve `deleted=true` korunur. Fiziksel olarak bulunamayan parent için yalnız `id` ve `deleted=true` dönebilir.

`ChatMessageResponse`: `messageId`, `user`, `content`, `replyTo`, `createdAt`, `editedAt`, `deleted`.

`ArgumentResponse`: `argumentId`, `participantId`, `user`, `side`, `content`, `replyTo`, `createdAt`, `updatedAt`, `reactionCounts`, `myReaction`.

`myReaction` alanı yalnız REST argument okumasında (`GET /debates/{id}/arguments`) isteği yapan kullanıcının kendi tepkisini taşır; `ARGUMENT_ADDED`/`ARGUMENT_UPDATED` dahil tüm WebSocket payload'larında `myReaction` `null`'dır — abone kendi tepkisini bu REST okumasından bilir, broadcast'ten okumaz. Chat/argument REST response'u ile `SENT`/`EDITED` ve `ADDED`/`UPDATED` WebSocket event payload'u `myReaction` dışında aynı response sözleşmesini kullanır.

### Reaction

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `REACTION_UPDATED` | POST / PUT / DELETE /debates/{id}/argument/{argId}/react | ReactionSnapshot |

ReactionSnapshot: `argumentId` (String), `reactionCounts` (Map<String,Integer>), `actorUserId` (Integer), `actorEmoji` (String, silmede `null`).

`actorUserId` ve `actorEmoji` bu reaksiyon işlemini gerçekleştiren kullanıcıyı tanımlar; snapshot'ta `userReaction` alanı yoktur. Event debate topic'ine broadcast edildiği için actor bilgisi her subscriber'ın kendi reaksiyonu olarak yorumlanmamalıdır; kişi bazlı kesin görünüm için REST reaction cevabı ve `ArgumentResponse.myReaction` esas alınmalıdır.

### Vote

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `VOTE_OPENED` | POST /debates/{id}/vote/open | Map(debateId, voteStatus) |
| `VOTE_CAST` | POST /debates/{id}/vote | VoteCountResponse |
| `MVP_VOTE_CAST` | POST /debates/{id}/mvp-vote | List<MvpVoteResult> |
| `VOTE_CLOSED` | POST /debates/{id}/vote/close | VoteCountResponse (team snapshot varsa) |
| `MVP_VOTE_CLOSED` | POST /debates/{id}/vote/close | List<MvpVoteResult> (MVP snapshot varsa) |

Vote akışı REST ile PG log'una yazılır, outbox + Kafka üzerinden ilerler. `VOTE_OPENED` `debate-websocket-sync` consumer'ından, `VOTE_CAST`/`MVP_VOTE_CAST`/`VOTE_CLOSED`/`MVP_VOTE_CLOSED` ise `debate-cache-sync` consumer'ından yayınlanır. Event data'sı ilgili anın Redis snapshot'ıdır; client gerektiğinde REST sonuç endpoint'i ile yeniden senkronize olmalıdır.

## Cursor-Based Pagination

Chat ve Argument listeleri cursor-based sayfalanır — page-based **değildir**.

| Parametre | Tip | Default | Açıklama |
|-----------|-----|---------|----------|
| `cursor` | String | — | Mesaj/argüman ID'si, sayfalama imleci |
| `direction` | String | `BEFORE` | `BEFORE` (eski kayıtlar) / `AFTER` (yeni kayıtlar) |
| `limit` | int | 20 | 1–100 arası |

Response (Chat & Argument): `messages`/`arguments` listesi + `hasOlder` + `hasNewer` boolean'ları. Cursor null ise en güncel sayfa döner; yön bu flag'lerle belirlenir.

Detay: Swagger → Debate Chat, Debate Action

## Reaction Veri Akışı

Reaction **Redis-first**'tir — Redis LIVE kaynak, MongoDB kalıcı kaynaktır.

```
POST/PUT/DELETE react → Redis (Lua atomic) → pending queue
    → DebateCompleted/DebateDepleted/DebateCancelled event → final bulk flush → MongoDB
WS REACTION_UPDATED → Redis'ten anlık snapshot
GET .../reactions → MongoDB'den kesin sonuç
```

`GET .../reactions` MongoDB'den okur. Debate tamamlanana, depleted olana veya iptal edilene kadar Redis'teki pending reaksiyonları içermeyebilir. `REACTION_UPDATED` WS event'i Redis'ten anlık yayınlanır.

## Error Code Numaraları

Tablo endpoint'e özgü domain hatalarını listeler. Geçersiz request/body alanları için debate-service `490 VALIDATION_ERROR`, geçersiz parametre için `493 INVALID_PARAMETER`; Gateway auth için `700 AUTHENTICATION_REQUIRED`/`701 INVALID_TOKEN` gelebilir. Client dallanmalarını `code` ile yapın. Tam katalog ve kullanıcı davranışı: [01-error-codes.md](01-error-codes.md).

| Endpoint | Error Codes |
|----------|-------------|
| GET `/debates/{id}/chat` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN`, `432 MESSAGE_NOT_FOUND` (cursor bulunamazsa) |
| POST `/debates/{id}/chat` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `410 PARTICIPATION_REQUIRED`, `432 MESSAGE_NOT_FOUND` (reply hedefi bulunamazsa) |
| PUT/DELETE `/debates/{id}/chat/{msgId}` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `410 PARTICIPATION_REQUIRED`, `430 CONTENT_OWNER_REQUIRED`, `432 MESSAGE_NOT_FOUND` |
| GET `/debates/{id}/arguments` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN`, `431 ARGUMENT_NOT_FOUND` (cursor bulunamazsa) |
| POST `/debates/{id}/argument` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `410 PARTICIPATION_REQUIRED`, `415 OBSERVER_ACTION_FORBIDDEN`, `431 ARGUMENT_NOT_FOUND` (reply hedefi bulunamazsa) |
| PUT/DELETE `/debates/{id}/argument/{argId}` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `410 PARTICIPATION_REQUIRED`, `415 OBSERVER_ACTION_FORBIDDEN`, `430 CONTENT_OWNER_REQUIRED`, `431 ARGUMENT_NOT_FOUND` |
| GET `/debates/{id}/argument/{argId}/reactions` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN` |
| POST `/debates/{id}/argument/{argId}/react` | `433 REACTION_ALREADY_EXISTS`, `436 REACTION_TYPE_INVALID` (geçersiz emoji) |
| PUT/DELETE `/debates/{id}/argument/{argId}/react` | `434 REACTION_NOT_FOUND`, `436 REACTION_TYPE_INVALID` (change'de geçersiz emoji) |
| POST `/debates/{id}/vote` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `410 PARTICIPATION_REQUIRED`, `440 OBSERVER_SIDE_REQUIRED`, `441 VOTING_NOT_OPEN` |
| POST `/debates/{id}/mvp-vote` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `410 PARTICIPATION_REQUIRED`, `441 VOTING_NOT_OPEN`, `443 SELF_VOTE_FORBIDDEN`, `444 MVP_CANDIDATE_INELIGIBLE` |
| POST `/debates/{id}/vote/open`, `/vote/close` | `400 DEBATE_NOT_FOUND`, `401 DEBATE_NOT_LIVE`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `442 VOTING_STATE_INVALID` |
| GET `/debates/{id}/votes`, `/mvp-votes` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN` |
| POST `/debates/{id}/end`, `/cancel` | `400 DEBATE_NOT_FOUND`, `403 DEBATE_STATE_INVALID`, `406 MANAGEMENT_PERMISSION_REQUIRED` |

`436 REACTION_TYPE_INVALID` `ReactionEmojiValidator` (ICU4J) emoji doğrulamasından gelir: tek grafem kümesi gerekir; NFC normalize + VS16 strip uygulanır, kontrol (`Cc/Cf (ZWJ hariç)/Co`) karakterleri ve toplam `Mn ≥ 2` (VS16 strip sonrası) reddedilir; UTF-8 32 byte ve 8 code point üst sınırı vardır. Cap (`reactions.max-count-cells`) aşımı hata döndürmez, sessiz no-op'tur.

Detay: Swagger → Debate Chat, Debate Action, Debate Vote

Club-scope debate'de chat, argument, reaction ve vote yetkileri participant status/side kurallarıyla aynıdır; club membership yalnız debate'e ilk katılım durumunu etkiler. Club kuralları için `05-clubs.md`.
