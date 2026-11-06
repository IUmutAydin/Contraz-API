# Debate Yaşam Döngüsü

## State Machine

DRAFT ───────┐
             ├──start──▶ LIVE ──end──▶ COMPLETED
SCHEDULED ───┘             │
     └──cancel──▶ CANCELLED

LIVE ──(son creator/mod, 300sn)──▶ DEPLETED

| İşlem | Yetki |
|--------|-------|
| Oluştur | Herkes |
| Güncelle/Sil | CREATOR |
| start/end/cancel | CREATOR, MODERATOR |
| DEPLETED | Otomatik (300sn grace period) |

DEPLETED mekanizması için → Detay: 11-presence.md

### End ve cancel koşulları

- `POST /debates/{id}/end` yalnız `LIVE` debate üzerinde creator veya moderator tarafından çağrılabilir.
- Debate'in `voteStatus` değeri `OPEN` ise end, oylamayı mevcut closeVote akışıyla otomatik kapatır (Redis snapshot; yoksa PG fallback); `VOTE_CLOSED` ardından `DEBATE_COMPLETED` yayınlanır.
- Oylama hiç açılmamış veya daha önce kapatılmışsa end işlemi devam eder. Oylama kapanırken Redis snapshot'ı `DebateOutcome` içine yazılmışsa bu outcome korunur.
- `POST /debates/{id}/cancel` yalnız `SCHEDULED` debate üzerinde creator veya moderator tarafından çağrılabilir. `DRAFT`, `LIVE`, `COMPLETED`, `CANCELLED` ve `DEPLETED` durumları cancel için geçersizdir (`400`, `DEBATE_STATE_INVALID`).
- Cancel edilen debate için `DebateOutcome` oluşturulmaz; sonuç endpoint'leri boş sonuç döndürür.
- `DEPLETED`, son creator/moderator ayrıldıktan sonra çalışan otomatik orphan-room temizliğidir. Client bu geçişi başlatamaz; vote close yerine kullanılmaz.

## Oluşturma

format, visibility, `maxParticipants` (2–200; odadaki toplam kişi — creator, moderatör, debater ve observer dahil — sayılır; gönderilmezse varsayılan 200), `maxDebaters` (FOR + AGAINST kabul debater toplamı, 2–20; gönderilmezse varsayılan 20; `ONE_VS_ONE` formatında 2'ye sabitlenir), tags (sadece mevcut tag'lerden) ve isteğe bağlı `clubId` alınır. `CLUB` visibility kullanıldığında `clubId` zorunludur; creator ilgili club'ta accepted member olmalıdır. Club id oluşturma sonrasında PUT/PATCH ile değiştirilemez. Limit alanları (`maxParticipants`, `maxDebaters`) oluşturma sonrasında değiştirilemez; PUT ve PATCH istekleri limit alanı içermez.

Create, PUT ve PATCH isteklerinde metin alanı limitleri:

| Alan | Üst sınır | UI önerisi |
|------|-----------|------------|
| `title` | 80 karakter | Tek satırlı başlık alanı ve karakter sayacı kullanın. |
| `description` | 400 karakter | Kısa tanıtım metni olarak düzenleyin; kalan karakteri gösterin. |
| `rules` | 300 karakter | Kısa ve taranabilir kurallar metni için çok satırlı alan ve sayaç kullanın. |
| `tags` | En fazla 10 öğe; her öğe 30 karakter | Yalnız mevcut tag'leri seçtirin; formda seçilebilir tag sayısını sınırlandırın. |

PATCH'te bu alanlar gönderilmezse mevcut değer korunur; gönderilen metinler aynı üst sınırları aşamaz.

`durationMinutes` 1–480 dakika aralığındadır; bu aralığın dışındaki değerler reddedilir.

### Format değişimi

PUT/PATCH'te format alanı değiştirilebilir; format değiştiğinde `maxDebaters` servis tarafında forma göre normalize edilir:

- Format değişmiyorsa limitler (mevcut `maxDebaters`, `maxParticipants`) dokunulmadan korunur.
- TEAM/FREE_FOR_ALL → `ONE_VS_ONE`: mevcut ACCEPTED debater sayısı (side=OBSERVER hariç) 2'den fazlaysa `407 DEBATE_DEBATER_CAPACITY_REACHED` (HTTP 409) döner ve debate hiçbir alan güncellenmez (transaction rollback); 2 veya daha az ise `maxDebaters` 2'ye sabitlenir.
- `ONE_VS_ONE` → TEAM/FREE_FOR_ALL: `maxDebaters` varsayılan 20'ye döner.
- `maxParticipants` format değişiminden hiçbir durumda etkilenmez.

## WS Event'leri

Hepsi `/topic/debate/{id}` broadcast'ine, `WsSessionPayload` data tipi ile yayınlanır. Kişisel lifecycle bildirimleri notification-service tarafından ayrı notification WebSocket'inde gönderilir. Detay: 10-websocket.md ve 12-client-social-and-notifications.md

| Event | Tetikleyici REST |
|-------|-----------------|
| DEBATE_STARTED | POST /debates/{id}/start |
| DEBATE_COMPLETED | POST /debates/{id}/end |
| DEBATE_CANCELLED | POST /debates/{id}/cancel |
| DEBATE_UPDATED | PUT/PATCH /debates/{id} |
| DEBATE_DELETED | DELETE /debates/{id} |
| DEBATE_DEPLETED | Otomatik (300sn timer) |

**WsSessionPayload:** debateId, title, status, format, visibility, tags (List\<String\>), startedAt (Instant), endedAt (Instant)

## Listeleme

| Endpoint | Pagination | Kaynak |
|----------|-----------|--------|
| GET /debates | Page-based (Spring Pageable) | MongoDB |
| GET /debates/participated | Page-based (Spring Pageable) | MongoDB |
| GET /debates/live | YOK | Redis cache |
| GET /debates/tags | YOK (liste) | PostgreSQL |
| GET /debates/{id} | YOK | Redis / MongoDB |

**GET /debates** — Spring Pageable (`page`, `size`, `sort` parametreleri)
- Default sort: `createdAt,DESC`
- Sort alanları: createdAt, scheduledAt, startedAt, title, debateId
- Filtreler: status, visibility, format, tags (List\<String\>), search (title/description), creatorId, clubId (ör. `GET /debates?clubId=7`)
- `clubId` gönderilirse yalnızca ilgili club'a bağlı debate'ler döner; gönderilmezse tüm club'lardaki ve club dışındaki debate'ler listelenebilir. Bu filtre üyelik şartı getirmez; genel liste herkese açıktır.
- Response: `Page<DebateListResponse>` (content, totalPages, totalElements, ...)

**GET /debates/participated** — `userId` zorunludur; belirtilen kullanıcının `DECLINED` dışındaki participant kayıtlarına ait debate'leri sayfalı döner. `JOIN_REQUESTED` kayıtları dahildir.

**GET /debates/live** — Filtreli liste (pagination yok)
- Filtreler: format, visibility, tags, search
- Kaynak Redis LIVE cache'tir. Cache'teki club özeti yalnız `clubId`, `clubTitle` ve `clubBannerRef` alanlarından oluşur.
- Club'a özel scope, üyelik veya `clubId` filtresi uygulanmaz.

**GET /debates/tags** — Tüm tag'ler, kullanım sayısı ile

## Error Codes

Tablo endpoint'e özgü domain hatalarını listeler. Body/query validation için `490 VALIDATION_ERROR` veya `493 INVALID_PARAMETER`; Gateway auth için `700 AUTHENTICATION_REQUIRED`/`701 INVALID_TOKEN` da dönebilir. Client işlem kararını `code` alanıyla vermelidir. Tam katalog: [01-error-codes.md](01-error-codes.md).

| Endpoint | Error Codes |
|----------|-------------|
| POST `/debates` | `421 CLUB_ACCESS_FORBIDDEN`, `422 CLUB_SCOPE_INVALID`, `435 TAG_NOT_FOUND` |
| PUT/PATCH `/debates/{id}` | `400 DEBATE_NOT_FOUND`, `403 DEBATE_STATE_INVALID`, `405 CREATOR_PERMISSION_REQUIRED`, `407 DEBATE_DEBATER_CAPACITY_REACHED`, `422 CLUB_SCOPE_INVALID`, `423 CLUB_ID_IMMUTABLE`, `435 TAG_NOT_FOUND` |
| DELETE `/debates/{id}` | `400 DEBATE_NOT_FOUND`, `403 DEBATE_STATE_INVALID`, `405 CREATOR_PERMISSION_REQUIRED` |
| GET `/debates/{id}` | `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN` |
| POST `/debates/{id}/start`, `/end`, `/cancel` | `400 DEBATE_NOT_FOUND`, `403 DEBATE_STATE_INVALID`, `406 MANAGEMENT_PERMISSION_REQUIRED` |

Detay: Swagger → Debate, Debate Session

Club modelinin, membership lifecycle'ının ve CLUB scope katılımının ayrıntıları için `05-clubs.md` dosyasına bakın.

---

## Voice Chat (LiveKit)

Debate canlı oturumunda sesli iletişim LiveKit SFU üzerinden gerçekleşir. Token + mic management REST uçlarından, gerçek ses trafiği LiveKit üzerinden akar.

### Token

`POST /debates/{id}/voice/token` → LiveKit JWT döner. canPublish izni role göre:
- CREATOR / MODERATOR → her zaman publish edebilir
- OBSERVER → başlangıçta publish edemez, moderator izniyle mic alır

`POST /debates/{id}/voice/token/refresh` → aynı sözleşmeyle yeni LiveKit JWT üretir. Refresh/rejoin'de mic izni sıfırlanır (yeni session); izin `/mic/grant` üzerinden yeniden talep edilir.

### Mic ve El Yönetimi

| Endpoint | Yetki | Açıklama |
|----------|-------|----------|
| POST /debates/{id}/mic/grant | CREATOR, MODERATOR | Belirli katılımcıya mic ver (tüm accepted katılımcılar) |
| POST /debates/{id}/mic/revoke | CREATOR, MODERATOR | Mic geri al (her grant revoke edilebilir — moderatör dahil; muafiyet yalnız CREATOR) |
| POST /debates/{id}/mic/request | ACCEPTED | Mic talep et (el kaldır) |
| POST /debates/{id}/voice/hand/lower | ACCEPTED | Kendi kalkan eli indir |
| POST /debates/{id}/voice/hand/{userId}/clear | CREATOR, MODERATOR | Belirli katılımcının kalkan elini temizle |
| POST /debates/{id}/mic/team | CREATOR, MODERATOR | Tüm FOR/AGAINST tarafına mic ver (OBSERVER dahil diğer taraf mute) |
| POST /debates/{id}/mic/mute-all | CREATOR, MODERATOR | Creator ve moderator dışındaki herkesi sustur |
| POST /debates/{id}/mic/grant-all | CREATOR, MODERATOR | Creator ve moderator dışındaki tüm katılımcılara mic ver |

El/komut endpoint'leri idempotenttir: el zaten inikken lower/clear 204 no-op döner. Revoke idempotenttir; moderatör verdiği grant de revoke edilebilir (moderatörün token ayrıcalığı muafiyet sağlamaz), muafiyet yalnız CREATOR grant'indedir — sözleşme: [../operations/livekit/contract/permissions.md](../operations/livekit/contract/permissions.md) (Kural notları, D8).

Voice endpoint'lerinde `400 DEBATE_NOT_FOUND`, `402 DEBATE_ACCESS_FORBIDDEN`, `406 MANAGEMENT_PERMISSION_REQUIRED`, `410 PARTICIPATION_REQUIRED`, `450 VOICE_PROVIDER_UNAVAILABLE` ve `451 VOICE_ACTION_FORBIDDEN` domain hataları uygulanabilir. Ayrıca konuşmacı tavanı doluyken `452 VOICE_SPEAKER_CAPACITY_REACHED` (`mic/grant`, `mic/team` ve `grant-all` işlemlerinde) dönebilir; tavan `maxSpeakers=10` (env `LIVEKIT_MAX_SPEAKERS`) değeridir ve canlı `listParticipants` sayımıyla zorlanır. Token endpoint'i erişimi ve participant durumunu doğrular; mic yönetim uçları creator/moderator yetkisi ister. Request validation ve auth hataları için yukarıdaki ortak client kuralı geçerlidir. Voice endpoint yetki ve no-op matrisleri: [../operations/livekit/contract/permissions.md](../operations/livekit/contract/permissions.md).

Detay: Swagger → Voice Chat
