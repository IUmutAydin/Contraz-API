# İş Kuralları (Quick Checklist)

Bu dosya feature rehberlerindeki kuralları hızlı kontrol etmek içindir; client akışları, request/response sözleşmeleri ve hata davranışları konu dosyalarında açıklanır.

## Oy
- Team vote (`POST /debates/{id}/vote`) için yalnız side=OBSERVER ve status=ACCEPTED katılımcı oy verebilir
- Team vote'ta `FOR` veya `AGAINST` seçilir ve oy değiştirilebilir
- MVP vote (`POST /debates/{id}/mvp-vote`) için side bağımsız status=ACCEPTED katılımcı oy verebilir
- MVP vote adayı aynı debate içindeki başka bir accepted participant olmalıdır; kullanıcı kendisine oy veremez
- MVP vote'ta voter yeni bir aday seçerek oyunu değiştirebilir
- Her iki vote tipi için oylama OPEN ve debate LIVE olmalıdır
- Team vote ve MVP vote aynı debate içinde birlikte kullanılabilir
- Team vote aggregation'ı ile MVP vote aggregation'ı birbirinden bağımsızdır

## Katılımcı
- PUBLIC debate: join anında ACCEPTED
- INVITE_ONLY debate: join → JOIN_REQUESTED → approve → ACCEPTED
- INVITE_ONLY debate: invite → INVITED → accept/decline
- CLUB debate: accepted club member join ile ACCEPTED olur; diğer kullanıcılar (club üyesi olmayanlar dahil) JOIN_REQUESTED olur
- Debate invite search: kaydı olmayan veya `LEFT` participant aday olur; diğer tüm participant durumları ve creator/requester block ilişkileri sonuçtan çıkarılır
- CREATOR kicklenemez; kendi isteğiyle ayrılabilir ve ayrıldıktan sonra CREATOR rolünü koruyarak LEFT durumuna geçer
- CREATOR moderator rolünü kaybedemez
- `maxParticipants` 2–200 aralığındadır (varsayılan 200) ve odadaki toplam kişiyi — creator, moderatör, debater ve observer dahil — sayar
- `maxDebaters` FOR + AGAINST kabul debater toplamını sınırlar; 2–20 aralığındadır (varsayılan 20), `ONE_VS_ONE` formatında 2'ye sabitlenir
- Limit alanları (`maxParticipants`, `maxDebaters`) oluşturma sonrasında değiştirilemez; PUT/PATCH istekleri limit alanı içermez
- Format değişimi debater limitini forma göre normalize eder: TEAM/FREE_FOR_ALL → `ONE_VS_ONE` geçişinde ACCEPTED debater (OBSERVER hariç) 2'den fazlaysa `407 DEBATE_DEBATER_CAPACITY_REACHED` döner ve hiçbir alan güncellenmez; 2 veya daha azsa `maxDebaters` 2'ye sabitlenir
- `ONE_VS_ONE` → TEAM/FREE_FOR_ALL geçişinde `maxDebaters` varsayılan 20 olur; format değişmezse limitler korunur ve `maxParticipants` format değişiminden etkilenmez

## Durum (Debate)
- DRAFT / SCHEDULED → LIVE (start, CREATOR/MODERATOR)
- LIVE → COMPLETED (end, CREATOR/MODERATOR)
- SCHEDULED → CANCELLED (cancel, CREATOR/MODERATOR)
- LIVE debate'te `voteStatus=OPEN` iken end çağrılırsa oylama mevcut closeVote akışıyla otomatik kapatılır (Redis snapshot; yoksa PG fallback) ve end devam eder
- LIVE → DEPLETED (otomatik, son creator/moderator 300sn sonra)
- DEPLETED client tarafından başlatılamaz ve vote close yerine geçmez
- SİLİNMİŞ debate'ler soft-delete

## Club
- Club'lar `PUBLIC` veya `PRIVATE` olabilir; club listesi ve profili membership'den bağımsız olarak tüm kullanıcılara açıktır
- `PUBLIC` club join işlemi membership'i doğrudan `ACCEPTED` yapar
- `PRIVATE` club join işlemi `JOIN_REQUESTED` oluşturur
- Club membership lifecycle'ı ile debate participant lifecycle'ı birbirinden bağımsızdır
- Club invite search: kaydı olmayan veya `LEFT` membership aday olur; `JOIN_REQUESTED` dahil diğer tüm membership durumları ve aramayı yapan kişi/Club creator'ı ile iki yönlü block ilişkisi bulunan adaylar sonuçtan çıkarılır
- Creator ve accepted moderator club yönetebilir; creator club'ı soft-delete eder ve creator club'tan ayrılamaz
- User hesabı silindiğinde user-service FK cascade ilgili membership satırlarını siler; Club kaydı açık kalır
- Club'tan kicked kullanıcı club'ı ve genel debate listelerini okuyabilir; CLUB debate detayını yalnız accepted debate participant ise okuyabilir
- Club'tan kicked kullanıcı debate join request gönderebilir veya invite edilebilir
- `CLUB` visibility'li debate'in club'ı olmalıdır; debate `clubId` değeri oluşturma sonrasında PUT/PATCH ile değiştirilemez
- `GET /debates` ve `GET /debates/live` genel listeleridir; club scope için ek liste kısıtlaması yoktur
- MongoDB `ClubEmbed` ve Redis `LiveDebateDocument` club için yalnız id, title ve banner taşır

## Dosya
- Max 5 MB (config ile değiştirilebilir)
- Profil resmi: sadece PNG, JPEG, GIF, WebP
- Profil resmi ve Club banner dosya adı en fazla 255 karakter; `contentType` en fazla 127 karakter
- Upload URL 5dk geçerli; download URL public CDN URL'idir ve `?v={updatedAt}` ile version'lanır
- S3 upload isteğinde API response'undaki `Cache-Control: public, max-age=31536000, immutable` header'ı kullanılmalıdır
- Confirm 5dk içinde yapılmazsa cleanup
- Profil resmi ve Club banner değişiminde aynı metadata satırı ve sabit object key yeniden kullanılır
- Profil resmi veya Club banner silindiğinde ilgili object S3'ten kaldırılır ve user-service'teki URL alanı temizlenir
- Profil resmi **otomatik** güncellenir (file-service event bridge)
- Client `PUT /user/me/profile` ile pp set edemez (alan artık request'te yok)
- Profil resmi WS event publish ETMEZ

## Tag
- Sadece mevcut tag'ler kullanılabilir
- Yeni tag oluşturulamaz
- Debate başına en fazla 10 tag gönderilebilir; her tag en fazla 30 karakter olabilir

## Metin uzunlukları
- Club: title 80, description 400, rules 800 karakter üst sınırı
- Debate: title 80, description 400, rules 300 karakter üst sınırı; `durationMinutes` 1–480 dakika
- Chat: 200 karakter; argument: 500 karakter üst sınırı
- Profil: bio 120, education 80, location 60 karakter üst sınırı
- Ayrıntılar ve istemci form önerileri: `02-authentication.md`, `05-clubs.md`, `06-debate-lifecycle.md`, `08-interactions.md`, `09-file-upload.md`

## Reaction
- Bir argüman için tek reaksiyon (add → change → remove)
- Reaction write authenticated kullanıcı kimliğiyle yapılır
- Mevcut write yolu debate, argument veya participant varlığını doğrulamaz
- Redis-first write, yalnızca debate tamamlanma, depletion veya iptal event'inde MongoDB'ye flush edilir
- Geçersiz emoji girdisi `436 REACTION_TYPE_INVALID` döndürür (ReactionEmojiValidator/ICU4J: tek grafem kümesi, NFC + VS16 strip, `Cc/Cf (ZWJ hariç)/Co` ve `Mn ≥ 2` reddi; UTF-8 32 byte, 8 code point)
- WS `REACTION_UPDATED` payload'ı (`ReactionSnapshot`) `userReaction` taşımaz; alanlar `argumentId`, `reactionCounts`, `actorUserId`, `actorEmoji`'dir
- `myReaction` yalnız REST argument okumasında dolar; tüm WS payload'larında `null`'dur

## Chat & Argüman
- Chat: ACCEPTED katılımcı gönderebilir; OBSERVER dahildir
- Argüman: debate LIVE olmalı; ACCEPTED ve FOR/AGAINST tarafındaki katılımcı gönderebilir
- Düzenleme/silme: sadece mesaj/argüman sahibi; CREATOR/MODERATOR override'ı yoktur
- Yeni reply parent'ı aynı debate içinde bulunmalı ve silinmemiş olmalıdır
- Response ve WS payload'ında `replyTo`, parent UUID yerine güncel preview nesnesidir

## Presence
- Online = WS SUBSCRIBE /topic/debate/{id} yapmış
- Offline = yalnızca gerçek WS disconnect; `UNSUBSCRIBE` tek başına offline yapmaz (PresenceChannelInterceptor UNSUBSCRIBE'i no-op sayar, offline `WebSocketDisconnectEvent` üzerinden session ID doğrulanarak işlenir)
- Heartbeat REST endpoint yok — WS-driven
- Ayrıntı: `11-presence.md`

## Voice Chat (LiveKit)
- Token REST üzerinden alınır, gerçek ses LiveKit SFU üzerinden akar
- Token uçları: `POST /debates/{id}/voice/token` ve `POST /debates/{id}/voice/token/refresh`
- El uçları: `POST /debates/{id}/voice/hand/lower` (kendi eli) ve `POST /debates/{id}/voice/hand/{userId}/clear` (moderatör temizliği)
- canPublish: CREATOR/MODERATOR her zaman, OBSERVER moderator izniyle
- mic/grant/revoke/team/grant-all/mute-all: SADECE CREATOR + MODERATOR
- mic/request: ACCEPTED katılımcı
- OBSERVER moderator izniyle mic alabilir, el kaldırabilir
- teamMic (FOR/AGAINST): seçili tarafa mic verilince diğer tüm accepted katılımcılar (OBSERVER dahil) mute edilir
- Konuşmacı tavanı `maxSpeakers=10` (env `LIVEKIT_MAX_SPEAKERS`); `mic/grant`, `mic/team` ve `grant-all` işlemleri tavan doluyken `452 VOICE_SPEAKER_CAPACITY_REACHED` (HTTP 409) döndürür
- El/komut endpoint'leri idempotent: el inikken lower/clear 204 no-op

## Blok Erişimi
- Block guard `DebateBlockAccessGuard` üzerinden debate-service'te uygulanır: katılım (join), davet (invite), kabul/onay (accept/approve), WS subscription, LiveKit token ve listeleme/arama akışlarında kontrol edilir
- `join`, `accept`, `approve` ve debate read/subscription/LiveKit token erişimi requester ↔ creator block ilişkisinde `402 DEBATE_ACCESS_FORBIDDEN` döner
- `invite` üç yönlü doğrulanır: davet eden ↔ creator, hedef ↔ creator ve hedef ↔ davet eden; ihlalde `417 INVITATION_NOT_ALLOWED` döner
- Invite search aday listesi, hem davet eden hem creator'ın block listeleriyle filtrelenir; debate list/arama sonuçları da engellenen creator'ların debate'lerini dışlar
- KICKED participant yeniden join veya invite ile erişim kazanamaz; yalnız creator/moderator `unkick` participant durumunu `LEFT`'e alabilir
- Arşivlenmiş (`deleted`) debate'lerin listelerden filtrelenmesi bilinçli olarak kapsam dışıdır; mevcut listeler soft-delete filtresiyle çalışır

## Yetki Özeti
| İşlem | Yetki |
|-------|-------|
| Debate oluştur | Herkes |
| Debate güncelle/sil | CREATOR |
| start/end/cancel | CREATOR + MODERATOR; cancel yalnız SCHEDULED |
| invite/approve/kick | CREATOR + MODERATOR |
| moderator ata/kaldır | SADECE CREATOR |
| side change | CREATOR + MODERATOR |
| leave | Kendisi (CREATOR dahil; ayrıldıktan sonra rolü korunur) |
| vote open/close | CREATOR + MODERATOR |
| voice token | ACCEPTED (herkes bağlanabilir) |
| mic grant/revoke/team/grant-all/mute-all | CREATOR + MODERATOR |
| mic request | ACCEPTED |

## Referanslar
- Ortak hata sözleşmesi: 01-error-codes.md
- Auth, hesap ve profil: 02-authentication.md
- Mobil OAuth: 03-oauth-mobile-client-integration.md
- Yaş ve legal acceptance: 04-legal-acceptance.md
- Club ve membership: 05-clubs.md
- Debate lifecycle: 06-debate-lifecycle.md
- Katılımcı akışı: 07-participant-flow.md
- Chat/argüman/reaction/oy: 08-interactions.md
- Dosya: 09-file-upload.md
- WebSocket: 10-websocket.md
- Presence: 11-presence.md
- Social Graph ve notifications: 12-client-social-and-notifications.md
- Moderation/report: 13-moderation-and-reporting.md
