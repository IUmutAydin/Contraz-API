# Moderation ve Report Mekanizması

Durum: Kademeli uygulama planı

## 0. Mevcut durum ve devam sırası

Tamamlanan temel parçalar:

- Report/action native enum'ları, entity'leri, repository'leri, mapper'ları ve migration'ı.
- `DEBATE` report endpoint'i, evidence snapshot'ı, outbox event'i ve user-service report consumer'ı.
- Admin report list/detail endpoint'leri ve `ADMIN` role guard'ları.
- `DEBATE` content remove action'ı, debate-service consumer'ı ve bağımsız delete/restore endpoint'leri.
- `CHAT`/`ARGUMENT` action consumer'ı, Mongo `deleted` işlemleri ve admin delete/restore endpoint'leri.
- `CHAT`/`ARGUMENT` report endpoint'leri; hedef içerik ve 5 önce/5 sonra server-side evidence listeleri.
- `CLUB` admin delete/restore işlemleri; domain sorumluluğu `ClubService` içindedir.
- `PROFILE` report endpoint'i ve public profil evidence snapshot'ı; profil için delete/restore action'ı yoktur.
- Moderation kaynaklı chat/argument işlemlerinde WS publish yapılmaması; canlı debate WS delete bildiriminin aktif abonelikle sınırlandırılması.

Sıradaki uygulama sırası:

1. Rate limit, duplicate report, retry/DLT ve integration testleri.

## 1. Temel kararlar

- Ayrı moderation servisi ve ayrı PostgreSQL instance oluşturulmaz.
- Report ve admin action kayıtları user-service PostgreSQL içinde tutulur.
- `ModerationTargetVariant` kullanılmaz. Report tek bir kategori taşır.
- Kod enum değerleri:
  - `PROFILE`
  - `PROFILE_PICTURE`
  - `CLUB`
  - `CLUB_BANNER`
  - `DEBATE`
  - `CHAT`
  - `ARGUMENT`
- `PP` yalnızca client/UI kısa adıdır; backend enum adı `PROFILE_PICTURE` olur.
- `ARGUEMENT` yerine mevcut domain adı olan `ARGUMENT` kullanılır.
- Client evidence gönderemez. Evidence hedef serviste oluşturulur.
- İçerik metni null yapılmaz. `CLUB`, `DEBATE`, `CHAT` ve `ARGUMENT` için `deleted=true` kullanılır.
- Kullanıcı chat `send/edit/delete` ve argument `add/update/delete` mutasyonlarını yalnız `LIVE` debate üzerinde yapabilir. Chat accepted observer yetkisini korur; argument side participant kontrolünü korur.
- Admin moderation delete/restore işlemleri `LIVE` şartına bağlı değildir ve kullanıcı WS mutasyonu yayınlamaz.
- Moderation action tek bir scope ve decision kaydeder; aynı report üzerinde en fazla bir `CONTENT` ve bir `USER` action'ı bulunabilir.
- İçerik geri alma moderation action'ının undo işlemi değildir; hedef servisin bağımsız restore endpoint'i ile yapılır.
- Content action kararı `PROFILE` hariç içerik kategorileri için kaydedilebilir. `PROFILE` yalnız report hedefidir; profil delete/restore işlemi sunulmaz.
- `PROFILE_PICTURE` ve `CLUB_BANNER` medya/ref kaldırma kategorileridir. Fiziksel S3 purge moderation transaction'ının parçası değildir.
- User sanction yalnız warning, temporary ban, permanent ban ve bağımsız unban içerir.
- `ModerationEventPublisher` eklenmez. Event üretimi ilgili transaction içinde mevcut `OutboxHelper` ile yapılır.
- Report ve user sanction outbox kayıtları `aggregate_type=moderation` ile `moderation.events` topic'ine route edilir.
- Debate içerik kaldırma event'leri `aggregate_type=moderation.debate` ile `moderation.debate.events` topic'ine route edilir.
- Profil fotoğrafı ve club banner cleanup event'leri `aggregate_type=moderation.file` ile `moderation.file.events` topic'ine route edilir.
- `moderation.debate.events` yalnız debate-service tarafından; `moderation.file.events` yalnız file-service tarafından tüketilir. Notification-service yalnız user action'larının bulunduğu `moderation.events` topic'ini dinler.
- `ModerationPolicy` adıyla merkezi switch-case sınıfı eklenmez.

## 2. Report modeli

### moderation_reports

| Alan | Tip | Açıklama |
|---|---|---|
| id | Integer | Report kimliği |
| reporterUserId | Integer | Report oluşturan kullanıcı |
| category | moderation_target_type | Yukarıdaki tek kategori enum'u |
| targetId | varchar(120) | Hedef id; `CHAT`/`ARGUMENT` için `debateId:contentId` |
| targetUserId | Integer nullable | Evidence ile doğrulanan hedef kullanıcı |
| reasonCode | varchar(32) | Sabit report sebebi |
| description | varchar(1000) nullable | Kullanıcı açıklaması |
| evidence | jsonb | Server-side inceleme snapshot'ı |
| status | moderation_report_status | `IN_REVIEW`, `ACTIONED`, `DISMISSED` |

`targetUserId` client'ın beyanı olarak kabul edilmez. Hedef servis evidence üretirken gerçek içerik sahibini event içine koyar.

### moderation_content_actions

| Alan | Tip | Açıklama |
|---|---|---|
| id | Integer | Content action kimliği |
| reportId | Integer | İlgili report |
| targetUserId | Integer nullable | İçerik sahibi |
| reasonCode | varchar(32) nullable | Admin kararı sebebi |
| note | varchar(1000) nullable | Admin notu |
| adminUserId | Integer | İlk kararı veren admin |
| updatedByAdminId | Integer nullable | Son güncelleyen admin |

Her report için partial unique index ile tek content action satırı tutulur.

### moderation_user_actions

| Alan | Tip | Açıklama |
|---|---|---|
| id | Integer | User action kimliği |
| reportId | Integer nullable | Report action'ı; doğrudan ban için null olabilir |
| decision | moderation_action_decision | `WARNING`, `TEMP_BAN`, `PERMANENT_BAN` |
| targetUserId | Integer | Yaptırım uygulanan kullanıcı |
| endsAt | timestamptz nullable | Yalnız temporary ban bitişi |
| reasonCode | varchar(32) nullable | Admin kararı sebebi |
| note | varchar(1000) nullable | Admin notu |
| adminUserId | Integer | İlk kararı veren admin |
| updatedByAdminId | Integer nullable | Son güncelleyen admin |

Her report için partial unique index ile tek user action satırı tutulur. `decision` ve `endsAt` kombinasyonları database constraint ile doğrulanır.

## 3. Evidence ve içerik servisleme

Report detail endpoint'i canlı olarak başka servise REST çağrısı yapmaz. Admin response'u report metadata'sını ve server-side `evidence` snapshot'ını birlikte döner.

Evidence'i hedef servis üretir:

| Kategori | Evidence |
|---|---|
| `DEBATE` | title, description, rules, creator ve debate zamanı |
| `CHAT` | `DebateDetailResponse` + kronolojik `messages` listesi: 5 önceki, hedef, 5 sonraki |
| `ARGUMENT` | `DebateDetailResponse` + kronolojik `arguments` listesi: 5 önceki, hedef, 5 sonraki |
| `CLUB` | title, description, rules, bannerRef, creator |
| `PROFILE` | public profil snapshot'ı; password/email içermez |
| `PROFILE_PICTURE` | file/ref metadata; binary içerik yok |
| `CLUB_BANNER` | file/ref metadata; binary içerik yok |

Akış:

1. Client report isteğini hedef servise gönderir.
2. Hedef servis target erişimini doğrular ve evidence oluşturur.
3. Debate-service kendi transaction outbox'ına `moderation.report.created` event'ini yazar; user-service profile, profile picture, club ve club banner report'larını aynı transaction içinde doğrudan `moderation_reports` tablosuna kaydeder.
4. user-service dış servis event'lerini tüketip report kaydını oluşturur.
5. Admin report detail user-service'ten metadata ve evidence snapshot'ını alır.

`CHAT` ve `ARGUMENT` evidence wrapper'ı `debate`, `messages` ve `arguments` alanlarını taşır. Kategoriye göre yalnız ilgili liste doldurulur; liste sırası `önceki → hedef → sonraki` şeklindedir. `targetId` event metadata'sında bulunduğu için listede ayrıca `target` alanı tutulmaz. Mongo document'ları doğrudan serialize edilmez.

Bu nedenle user-service debate-service veya file-service'e sync REST çağrısı yapmaz. Evidence silme kararından önce üretildiği için içerik sonradan `deleted=true` olsa bile admin incelemesi devam eder.

## 4. Action çözümleme

Merkezi `ModerationPolicy`, `ModerationTargetHandler` veya genel handler registry eklenmez. Action çözümleme iki kısa servis ve report/action admin controller ile yapılır:

- Content action yalnız kaldırma anlamına gelir ve `moderation_content_actions` içinde tutulur; karar alanı taşımaz.
- `WARNING`, `TEMP_BAN` ve `PERMANENT_BAN` yalnız `moderation_user_actions` içinde tutulur.
- Kategori, action'ın uygulanacağı servisi belirler; hedef servis kendi delete/restore metodunu sunar.
- `ModerationContentActionService` ve `ModerationUserActionService` önce `saveAction` ile kendi entity kaydını oluşturur; content action ilgili removal outbox event'ini üretir, user action ban/warning kararını user-service transaction'ında uygular.
- User karar event'i `moderation.events` topic'ine notification-service için gider; user-service kendi ban event'ini tekrar tüketmez. Debate content kararları `moderation.debate.events`, medya cleanup kararları `moderation.file.events` topic'ine gider.
- Debate ve file consumer'ları yalnız kendi topic'lerini dinler ve ilgili domain servislerini çağırır. Notification consumer yalnız `moderation.events` topic'ini kendi group'uyla izler.
- Admin report/action işlemleri `ModerationController` altında tutulur. Report dışı ban/unban, club remove-restore ve medya remove-restore endpoint'leri kendi domain controller'larındadır. Profile yalnız report endpoint'i sunar; report oluşturma endpoint'i hedef domain controller'ında bulunur.

Bu yapı, iki action'ı tek entity veya genel abstraction katmanına çevirmeden ayrı kayıtlarla taşır.

## 5. Admin kararları

Bir report üzerinde en fazla bir content ve bir user action bulunur. Aynı report için content remove ile user warning/ban birlikte uygulanabilir; admin paneli iki ayrı endpoint çağırır ve bunlar iki ayrı entity/table kaydı ile iki ayrı outbox event'i olarak tutulur.

- Content remove → `moderation_content_actions`.
- `WARNING`, `TEMP_BAN`, `PERMANENT_BAN` → `moderation_user_actions`.
- Content action ve user action endpoint'leri birbirinden bağımsızdır; her çağrı yalnızca kendi kararını uygular.
- User action içinde yeni karar mevcut kararı günceller; `updatedByAdminId` ve `updatedAt` audit bilgisini korur.
- İlk action report'u `ACTIONED` yapar; ikinci action aynı report üzerindeki diğer tablo kaydını oluşturur.

Content ve user action'ları ayrı entity/repository olarak tutulur; endpoint'ler tek `ModerationController` üzerinden aktiftir.

- `DEBATE`, `CLUB`, `CHAT`, `ARGUMENT`: moderation action ile remove; hedef servisin admin endpoint'i ile restore.
- `PROFILE_PICTURE`, `CLUB_BANNER`: user-service yalnız removal outbox event'i üretir; file-service trusted event ile owner kontrolü olmadan metadata/S3 cleanup yapar; normal file deletion event'i user-service canonical ref'i `null` yapar.
- `PROFILE`: yalnız report oluşturulur; profil content action, delete ve restore endpoint'i yoktur.
- Warning, temporary ban ve permanent ban user-service transaction'ında uygulanır.
- Temporary ban için `durationMs` alınır, server `endsAt` üretir.
- Permanent ban için `durationMs=null` ve `endsAt=null` kullanılır.
- Ban sırasında `accountLocked=true`, temporary ban için `accountLockedUntil=endsAt` yapılır ve refresh token'lar revoke edilir.
- Unban action satırını güncellemez; ayrı unban endpoint'i user state'ini ve auth token durumunu günceller.
- İçerik restore action satırını güncellemez; hedef servis `deleted=false` yapan bağımsız restore endpoint'i sağlar.
- `CLUB`, `DEBATE`, `CHAT` ve `ARGUMENT` için hedef servislerinde admin `DELETE` ve `POST .../restore` endpoint'leri bulunur.

## 6. Notification-service sözleşmesi

Notification-service yalnız gerçek kullanıcı etkisi oluşturan action'ları inbox ve WebSocket ile duyurur:

- `WARNING` → hedef kullanıcıya moderation warning.
- `TEMP_BAN` / `PERMANENT_BAN` → hedef kullanıcıya ban ve `endsAt` bilgisi.
- Unban için notification üretilmez.
- İçerik kaldırma notification üretmez; debate/club sahibi veya chat/argument yazarı ayrıca bilgilendirilmez.
- Moderation content action'ı için tüm club üyelerine veya debate katılımcılarına persistent notification fan-out yapılmaz. Moderation kaynaklı chat/argument delete ve restore işlemleri WS publish etmez.
- Reporter'a report sonucu notification'ı ilk sürümde gönderilmez; report durumu admin panelinde takip edilir.
- Normal club/debate lifecycle notification'ları bu karardan bağımsız olarak mevcut `recipientUserIds` kurallarıyla devam eder.

Her report için admin'e ayrı notification üretilmez; admin paneli `IN_REVIEW` report listesini kullanır. Notification consumer event idempotency için source event id/action id kullanır.

## 7. Kademeli uygulama sırası

### Adım 0 — Sözleşme ve migration

- [x] Feature branch: `feature/moderation-reporting`.
- [x] Tek kategori enum'u ve native PostgreSQL enum migration'ı.
- [x] Report/action entity, repository, mapper ve response DTO.
- [x] `ModerationTargetVariant` yok.
- [x] Report ve user action için `moderation.events`; debate content için `moderation.debate.events`; medya cleanup için `moderation.file.events` routing'i.

### Adım 1 — DEBATE report ve evidence

- [x] Debate-service report endpoint'i.
- [x] Report endpoint'lerinin debate, chat ve argument domain controller'larına taşınması.
- [x] Debate title/description/rules snapshot'ı.
- [x] Debate outbox event'i.
- [x] user-service report consumer'ı.
- [x] Admin list/detail endpoint'i.
- [x] Gateway route'ları.

Kabul: Admin detail report metadata'sını ve gerçek debate snapshot'ını gösterir.

### Adım 2 — DEBATE remove ve bağımsız restore

- [x] `DEBATE` action event handler.
- [x] user-service action outbox event'i.
- [x] debate-service event consumer'ı.
- [x] Debate admin delete/restore endpoint'leri.
- [x] Public sorgularda deleted debate filtresi.

Kabul: Debate text alanları korunur, yalnız `deleted` değişir.

### Adım 3 — CHAT ve ARGUMENT

- [x] `debateId:contentId` action target formatı.
- [x] Hedef içerik ve 5+5 message/argument context evidence listeleri.
- [x] Mongo document `deleted` remove işlemi.
- [x] Chat ve argument admin delete/restore endpoint'leri.
- [x] Debate-service action consumer'ı `CHAT` ve `ARGUMENT` kategorilerini işler.
- [x] Moderation delete/restore işlemlerinde WS publish yapılmaz.
- [x] Kullanıcı chat send/edit/delete işlemlerinde `LIVE` kontrolü.
- [x] Normal owner delete akışında WS yalnız `LIVE` debate için yayınlanır ve payload silen kullanıcıyı içermez.
- [x] Chat/argument report endpoint'leri ve server-side evidence snapshot'ları.

Kabul: Message/argument içeriği null edilmez; report event'i hedef serviste oluşturulan snapshot listesini taşır.

### Adım 4 — User sanction ve notification

- [x] Content ve user için ayrı action servisleri; tek `ModerationController` üzerinden admin akışı.
- [x] Aynı report için content ve user action'larının ayrı entity/table satırı ve event olarak kaydedilmesi.
- [x] Warning, temporary/permanent ban ve bağımsız unban.
- [x] `durationMs` doğrulaması ve server-side `endsAt` üretimi.
- [x] `accountLockedUntil`, refresh token revoke ve authentication kontrolü.
- [x] User-service'in user sanction kararlarını domain servislerinde doğrudan uygulaması ve `moderation.events` notification event'i üretmesi.
- [x] Notification-service moderation event consumer'ı.
- [x] Admin role guard testleri.

Kabul: Ban auth akışını kapatır, süresi bitince hesap tekrar authenticate olabilir.

### Adım 5 — CLUB ve medya kategorileri

- [x] `CLUB` aggregate remove işlemi.
- [x] Club admin delete/restore endpoint'leri.
- [x] Club report endpoint'i ve evidence snapshot'ı.
- [x] `CLUB_BANNER` ref remove ve file-service cleanup event'i.
- [x] `PROFILE_PICTURE` ref remove ve file-service cleanup event'i.
- [x] Club owner evidence doğrulaması.
- [x] Profile owner evidence doğrulaması.
- [x] Club banner ve profile picture report endpoint/evidence snapshot'ları.
- [x] File-service moderation content event consumer'ı ve mevcut profile/banner delete lifecycle'ına bağlanması.
- [x] File-service admin moderation delete/restore endpoint'lerinin kaldırılması; medya restore kapsam dışıdır.

Kabul: Club title/description/rules null edilmez; medya binary'si moderation transaction'ında fiziksel purge edilmez.

### Adım 6 — PROFILE

- [x] `PROFILE` report endpoint'i ve public snapshot evidence sözleşmesi.
- [x] Profile report'unun user-service içinde doğrudan `moderation_reports` kaydı olarak oluşturulması.
- [x] Profil delete/restore endpoint ve content action akışının kapsam dışında bırakılması.
- Report priority/rate-limit yalnız ayrı bir sonraki adım olarak değerlendirilir.

### Adım 7 — Operasyonel sağlamlaştırma

- Duplicate report ve rate limit.
- [x] Report oluşturulduğunda `IN_REVIEW` status'u; buradan yalnız `ACTIONED` veya `DISMISSED` geçişi.
- [x] Admin pagination/filter: status, reporterUserId, targetType, targetId ve targetUserId.
- DLT/retry/idempotency testleri.
- Swagger ve integration testleri.

## 8. Kapsam dışı

- Ayrı moderation servisi veya PostgreSQL.
- Client-supplied evidence.
- Profile field bazlı otomatik null/undo.
- Granular content creation restriction.
- Voice recording, transcript veya audio evidence.
- Otomatik report-count banı.
- Fiziksel S3 purge.
