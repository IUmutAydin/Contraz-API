# Etkileşimler

## Mimari: REST Yazar, WS Yayınlar

**Tüm yazma işlemleri REST ile yapılır. Sunucu sonucu WS ile broadcast eder.**

Client STOMP üzerinden sunucuya hiçbir mesaj göndermez — **server-push-only** mimarisi. Bir REST isteği başarılı olunca sunucu `/topic/debate/{id}` kanalına event yazar, tüm aboneler güncellenir.

WS protokol detayı (CONNECT, SUBSCRIBE, envelope): `08-websocket.md`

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

### Vote

| İşlem | Yetki |
|-------|-------|
| vote | side=OBSERVER + status=ACCEPTED |
| open / close | CREATOR, MODERATOR |

Oy değiştirilebilir; oylama OPEN olmalı.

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

`ArgumentResponse`: `argumentId`, `participantId`, `user`, `side`, `content`, `replyTo`, `createdAt`, `updatedAt`, `reactionCounts`.

Chat/argument REST response'u ile `SENT`/`EDITED` ve `ADDED`/`UPDATED` WebSocket event payload'u aynı response sözleşmesini kullanır.

### Reaction

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `REACTION_UPDATED` | POST / PUT / DELETE /debates/{id}/argument/{argId}/react | ReactionSnapshot |

ReactionSnapshot: `argumentId` (String), `reactionCounts` (Map<String,Integer>), `userReaction` (String, null olabilir).

### Vote

| Event | Tetikleyici REST | data |
|-------|-----------------|------|
| `VOTE_OPENED` | POST /debates/{id}/vote/open | Map(debateId, voteStatus) |
| `VOTE_CAST` | POST /debates/{id}/vote | VoteCountResponse |
| `VOTE_CLOSED` | POST /debates/{id}/vote/close | VoteCountResponse |

Vote akışı REST ile PG'ye yazılır, outbox + Kafka üzerinden ilerler; `VOTE_OPENED` `debate-websocket-sync` consumer'ından, `VOTE_CAST`/`VOTE_CLOSED` `debate-cache-sync` consumer'ından yayınlanır.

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
    → scheduled flush (5s) → MongoDB
WS REACTION_UPDATED → Redis'ten anlık snapshot
GET .../reactions → MongoDB'den kesin sonuç
```

`GET .../reactions` MongoDB'den okur (kesin/consolidated sonuç). `REACTION_UPDATED` WS event'i Redis'ten anlık yayınlanır — flush'tan önce geldiği için nihali sayıdan kısa süre fark edebilir.

## Error Code Numaraları

Açıklamalar: `07-error-codes.md`. Burada sadece numaralar + isim:

| Endpoint | Error Codes |
|----------|-------------|
| POST /debates/{id}/chat | 400 DEBATE_NOT_FOUND, 403 NOT_PARTICIPANT |
| PUT /debates/{id}/chat/{msgId} | 400, 405 NOT_OWNER, 407 MESSAGE_NOT_FOUND |
| DELETE /debates/{id}/chat/{msgId} | 400, 405 NOT_OWNER, 407 MESSAGE_NOT_FOUND |
| POST /debates/{id}/argument | 400, 403 NOT_PARTICIPANT, 404 OBSERVER_NOT_ALLOWED |
| PUT /debates/{id}/argument/{argId} | 400, 405 NOT_OWNER, 406 ARGUMENT_NOT_FOUND |
| DELETE /debates/{id}/argument/{argId} | 400, 405 NOT_OWNER, 406 ARGUMENT_NOT_FOUND |
| POST /debates/{id}/argument/{argId}/react | 400 validation, 416 DUPLICATE_REACTION |
| PUT /debates/{id}/argument/{argId}/react | 400 validation, 417 REACTION_NOT_FOUND |
| DELETE /debates/{id}/argument/{argId}/react | 417 REACTION_NOT_FOUND |
| POST /debates/{id}/vote | 400, 415 ONLY_OBSERVER_CAN_VOTE, 418 VOTING_NOT_OPEN |
| POST /debates/{id}/vote/open | 400, 409 NOT_CREATOR_OR_MODERATOR |
| POST /debates/{id}/vote/close | 400, 409 NOT_CREATOR_OR_MODERATOR |

Detay: Swagger → Debate Chat, Debate Action, Debate Vote

Club-scope debate'de chat, argument, reaction ve vote yetkileri participant status/side kurallarıyla aynıdır; club membership yalnız debate'e ilk katılım durumunu etkiler. Club kuralları için `11-clubs.md`.
