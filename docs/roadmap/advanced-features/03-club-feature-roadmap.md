# Club Feature Roadmap

Durum: Uygulandı

Bu doküman Club feature kapsamını, servis sınırlarını ve uygulama sonrası geçerli kararları tanımlar. Uygulama davranışı için servis kodu ve güncel API dokümanları esas alınır.

## 1. Kesinleşen temel kararlar

- Yeni bir `club-service` oluşturulmayacak.
- Club profili, üyelik ve club yönetimi `user-service` içindeki `club` sub-package'lerinde tutulacak.
- `user-service` club ve membership source of truth'u olacak.
- `debate-service`, mevcut Kafka/CDC standardı ile `Club` ve `ClubMembership` entity/table'larının yerel kopyalarını tutacak.
- Debate ile user-service'teki club arasında cross-service foreign key oluşturulmayacak. `debates.club_id` nullable olacak ve debate-service PostgreSQL'indeki yerel `clubs.club_id` alanına FK ile bağlanacak.
- Club üyelik başvurusu ve daveti için `ClubJoinRequest` veya `ClubInvitation` entity/table oluşturulmayacak.
- Üyelik lifecycle'ı, debate participant lifecycle'ını taklit eden tek `ClubMembership.status` alanında tutulacak.
- Club hard delete edilmeyecek. Club `BaseEntity.deleted=true` ile soft delete edilecek; user-service aktif Club listesi, profil ve katılım işlemlerinde silinmiş Club'ı kullanmayacak.
- Creator ve moderator aynı club yönetim yetkilerine sahip olacak. Tek fark, club'ı soft delete etme yetkisinin yalnızca creator'da olmasıdır.
- Creator club'dan ayrılamaz; club'ı soft delete edebilir.
- Unkick işlemi `KICKED -> LEFT` status geçişidir. Kullanıcı otomatik olarak active member yapılmaz; normal join akışıyla tekrar katılabilir.
- Unkick için kullanıcıya notification gönderilmeyecek.
- Debate içindeki `JOIN_REQUESTED` ile club içindeki `JOIN_REQUESTED` ayrı lifecycle'lardır. Club moderator'ı debate join request'lerini yönetemez; oda creator/moderator'ı yönetir.
- Club ve Club-scope debate okuma erişimi membership'den bağımsızdır. `PRIVATE` görünürlük yalnızca katılım kararını `JOIN_REQUESTED` yapar; kicked kullanıcı okuma yapabilir ancak accepted olmadığı için doğrudan katılamaz.
- Kullanıcı hesabı silindiğinde user-service'teki membership FK'leri `ON DELETE CASCADE` ile temizlenir; Club kaydı creator kimliğini plain `Integer` tuttuğu için açık kalır.

## 2. Paket yerleşimi

Mevcut user-service dosyaları topluca taşınmayacak. Yeni dosyalar mevcut katmanların altında sub-package olarak eklenecek:

```text
user-service/src/main/java/com/founder/userservice/
├── controller/club/
├── dto/club/
├── entity/club/
├── mapper/club/
├── repository/club/
├── service/club/
└── kafka/club/
```

Bu yapı mevcut `entity/user`, `entity/social`, `entity/outbox`, `kafka/event` ve `kafka/outbox` düzeniyle uyumlu tutulacak. Gerçekten iki domain tarafından kullanılan tipler olmadıkça mevcut user domaini `shared` adı altında yeniden organize edilmeyecek.

## 3. Servis sorumlulukları

| Servis | Sorumluluk |
|---|---|
| `user-service` | Club profili, membership status/role lifecycle'ı, join, invite, kick/unkick, moderator yönetimi ve club event üretimi |
| `debate-service` | Club genel bilgilerinin ve membership'lerin yerel `Club`/`ClubMembership` kayıtları, nullable `club_id`, club-scope oda katılımı ve lifecycle recipient merge'ü |
| `notification-service` | Mevcut user/debate consumer kalıplarıyla club yönetimi ve club'a bağlı debate lifecycle notification'ları |
| `file-service` | Banner için presigned upload, metadata, S3 lifecycle ve profile-picture akışına paralel event üretimi |

Servisler arası senkron REST kullanılmayacak. Debate-service, Club üyeliği ve Club lifecycle durumunu yerel `Club`/`ClubMembership` kayıtlarından okuyacak. Event sync tamamlanmadan gelen membership işlemleri için yerel FK/projection hatası uygun business error olarak ele alınır; ayrıca senkron REST veya consumer içinde başka servise sorgu yapılmaz.

## 4. Club domain modeli

### 4.1 `Club`

Önerilen alanlar:

- `id`: `Integer`, `IDENTITY`
- `creatorUserId`: plain `Integer`
- `title`
- `description`
- `rules`
- `bannerRef` veya banner event'inden gelen güvenli banner snapshot'ı
- `visibility`: `PUBLIC` veya `PRIVATE`
- `BaseEntity` audit alanları ve `deleted`

`user-service` canonical club kaydının yanında, `debate-service` aynı alanları taşıyan yerel bir `Club` entity/table'ı tutar. Club silme işleminde satır fiziksel olarak silinmez. `deleted=true` olduktan sonra:

- User-service Club listeleme, profil ve yeni katılım işlemlerinde club'ı döndürmeyecek.
- Debate-service yerel `Club` kaydı club'ın silinmiş durumunu taşıyacak.
- Club'a bağlı debateler fiziksel olarak korunabilecek; genel debate listesi Club filtresi veya ekstra Club scope kısıtlaması uygulamaz.
- Silinmiş club üzerinden yeni debate oluşturma, join ve club-scope erişim reddedilecek.

### 4.2 `ClubMembership`

Tek membership modeli önerisi:

| Alan | Açıklama |
|---|---|
| `id` | `Integer`, `IDENTITY` |
| `clubId` | Club kimliği; debate-service'teki `ClubMembership` senkron kaydında plain `Integer`, database FK'si yok |
| `userId` | Plain `Integer`; cross-service FK yok |
| `role` | `CREATOR`, `MODERATOR`, `MEMBER` |
| `status` | Debate-service'teki `ParticipantStatus` ile paralel club status enum'u |
| audit alanları | Mevcut entity/BaseEntity kurallarıyla uyumlu |

Membership lifecycle enum'u debate-service'teki `ParticipantStatus` ile aynı değerleri taşımalı:

```text
INVITED
JOIN_REQUESTED
ACCEPTED
DECLINED
KICKED
LEFT
```

Anlamları:

- `INVITED`: Club invite'i gönderilmiş, kullanıcı henüz kabul etmemiştir. Invite ayrı entity değil, membership satırıdır.
- `JOIN_REQUESTED`: Kullanıcı private club'a katılım istemiştir. Club creator/moderator'ı karar verir.
- `ACCEPTED`: Kullanıcı active club member'dır.
- `DECLINED`: Join request veya invite reddedilmiştir.
- `KICKED`: Club'a erişimi geçici olarak kapatılmıştır.
- `LEFT`: Kullanıcı club'dan ayrılmıştır veya kicked kullanıcı unkick edilmiştir.

Temel geçişler:

```text
PUBLIC join                 -> ACCEPTED
PRIVATE join                -> JOIN_REQUESTED
INVITED accept              -> ACCEPTED
INVITED decline             -> DECLINED
JOIN_REQUESTED approve      -> ACCEPTED
JOIN_REQUESTED reject       -> DECLINED
ACCEPTED leave              -> LEFT
ACCEPTED kick               -> KICKED
KICKED unkick               -> LEFT
LEFT rejoin                 -> ACCEPTED veya JOIN_REQUESTED
```

Creator'ın membership'i `role=CREATOR`, `status=ACCEPTED` olarak oluşturulmalı ve creator leave/kick/role düşürme işlemlerinden korunmalı. Moderator, aynı membership modelinde `role=MODERATOR` olarak tutulacak.

`clubId + userId` unique olmalı. Join request, invite ve üyelik listeleri status üzerinden filtrelenmeli; ayrı pending request/invitation tabloları veya relation'ları eklenmemeli.

### 4.3 Entity isimlendirme ve FK kararı

`projection` postfix'i kullanılmayacak. Her iki serviste de domain entity adı `Club` ve `ClubMembership` olacak; `user-service` canonical kaynağın, `debate-service` ise Kafka event'leriyle senkronize edilen yerel kopyanın sahibidir. Aynı isim farklı servislerin ayrı PostgreSQL sınırları içinde kullanılabilir.

FK kararı güncellenmiştir:

- `debate-service.debates.club_id -> debate-service.clubs.club_id` nullable local FK olarak kullanılacak. Bu, club'a bağlı debate üzerindeki Hibernate `Club` ilişkisinin doğrudan okunmasını sağlar.
- `debate-service.club_memberships.club_id` plain `Integer` olacak; üyelik user-service event'leriyle senkronize edildiği için FK oluşturulmayacak.
- `user_id`, `creator_user_id` gibi user-service sahipli ID'ler plain `Integer` kalacak; user-service PostgreSQL'ine cross-service FK kurulmayacak.
- `user-service.club_memberships.club_id` ve `user-service.club_memberships.user_id` aynı PostgreSQL içindeki `Club` ve `User` tablolarına FK ile bağlanacak; iki ilişki de `FetchType.LAZY` olacak ve `ON DELETE CASCADE` kullanacak.
- `Debate` entity'sinde club ilişkisi `@ManyToOne(fetch = FetchType.LAZY)` ile tutulacak. Ayrı bir explicit join sorgusu bu kararın parçası değildir.
- Club soft delete edildiğinde local `Club` satırı korunur; debate geçmişinin silinmemesi için `ON DELETE CASCADE` kullanılmayacak.

## 5. Club API ve yetki sınırı

Uygulanan endpoint yüzeyi aşağıdaki gibidir:

| İşlev | Veri modeli |
|---|---|
| Club oluşturma/güncelleme | `Club` |
| Public club'a katılma | `ClubMembership.status=ACCEPTED` |
| Private club'a katılma | `ClubMembership.status=JOIN_REQUESTED` |
| Invite gönderme/kabul/ret | Membership `INVITED -> ACCEPTED/DECLINED` |
| Join request listeleme/karar | Membership `status=JOIN_REQUESTED` |
| Üye kick/unkick | `ACCEPTED -> KICKED -> LEFT` |
| Moderator verme/alma | Membership `role` değişimi |
| Üyelik listeleme | Membership status/role filtresi |

Creator ve moderator için service-level yetki matrisi:

| İşlem | Creator | Moderator | Normal member |
|---|---:|---:|---:|
| Club profilini güncelleme | Evet | Evet | Hayır |
| Join request kabul/ret | Evet | Evet | Hayır |
| Invite gönderme | Evet | Evet | Hayır |
| Kick/unkick | Evet | Evet | Hayır |
| Moderator verme/alma | Evet | Evet | Hayır |
| Club soft delete | Evet | Hayır | Hayır |
| Club'dan ayrılma | Hayır | Evet | Evet |
| Club üzerinden debate açma | Evet | Evet | Evet |

Moderator invite edilecekse hedef kullanıcı için `role=MODERATOR`, `status=INVITED` membership satırı oluşturulabilir. Kabul sonrası status `ACCEPTED` olur; ilgili kullanıcıya mevcut notification mekanizmasıyla bildirim gider.

Club join request'leri club creator/moderator'ları tarafından yönetilir. Debate içindeki participant request'leri ise `DebateParticipant.status=JOIN_REQUESTED` üzerinde tutulmaya devam eder ve yalnızca ilgili debate'in creator/moderator'ı tarafından yönetilir. Club moderator'ına debate request yetkisi devredilmez.

## 6. Kafka ve event standardizasyonu

Yeni bir Kafka mekanizması, application-side publish yolu, generic envelope veya yeni CDC akışı eklenmeyecek. Mevcut outbox + Debezium EventRouter akışı aggregate type üzerinden `user.events`, `social.events` ve `club.events` topic'lerine route edilecek.

Mevcut `user-service.kafka.outbox.OutboxHelper` genel çağrısı şu imzayı kullanır:

```text
saveOutbox(aggregateId, aggregateType, eventType, payload)
```

Club domain işlemi aynı transaction içinde:

```text
Club/Membership değişikliği
    + OutboxHelper.saveOutbox(String.valueOf(clubId), "club", eventType, payload)
    -> Debezium CDC
    -> club.events
```

Event sözleşmesi mevcut debate event'lerini isim ve içerik disiplininde taklit etmeli:

- Event class'ları flat Java record olacak.
- `EventType` enum'unda event class eşlemesi yapılacak.
- Kafka record key, Debezium EventRouter'ın mevcut `aggregateid` davranışıyla club id olacak.
- `aggregateType` değeri `club`, `aggregateId` değeri club id olacak.
- Outbox id mevcut `__EventId__` header'ında taşınmaya devam edecek.
- Yeni generic `eventVersion`, nested context veya farklı bir envelope zorunlu hale getirilmeyecek.
- Consumer'ın ihtiyaç duyduğu club/member/profile preview alanları event record'unda açıkça taşınır.
- Debezium consumer'ları enrichment için MongoDB'ye veya başka bir servise gitmeyecek.
- Mevcut `DefaultErrorHandler`, üç retry, iki saniye backoff ve DLT davranışı korunacak.
- Yeni event'ler bilinmeyen event'leri yok sayan mevcut `@KafkaHandler(isDefault=true)` davranışıyla geriye dönük uyumludur.

Önerilen debate-paralel event isimleri:

| EventType | Event record | Kullanım |
|---|---|---|
| `CLUB_CREATED` | `ClubCreatedEvent` | Yerel `Club` kaydı oluşturma |
| `CLUB_UPDATED` | `ClubUpdatedEvent` | Yerel `Club` ve debate read model club snapshot'larını güncelleme |
| `CLUB_DELETED` | `ClubDeletedEvent` | Yerel `Club.deleted=true` ve erişim kapatma |
| `CLUB_MEMBER_JOINED` | `ClubMemberJoinedEvent` | Public/rejoin sonrası `ClubMembership` kaydı güncelleme |
| `CLUB_MEMBER_INVITED` | `ClubMemberInvitedEvent` | Invite veya moderator invite |
| `CLUB_MEMBER_ACCEPTED` | `ClubMemberAcceptedEvent` | Yerel `ClubMembership` status güncelleme |
| `CLUB_MEMBER_DECLINED` | `ClubMemberDeclinedEvent` | Yerel `ClubMembership` status güncelleme |
| `CLUB_MEMBER_LEFT` | `ClubMemberLeftEvent` | Yerel `ClubMembership` status güncelleme |
| `CLUB_MEMBER_KICKED` | `ClubMemberKickedEvent` | Yerel `ClubMembership` status `KICKED` |
| `CLUB_MEMBER_UNKICKED` | `ClubMemberUnkickedEvent` | Yerel status `KICKED -> LEFT`; notification yok |
| `CLUB_MEMBER_JOIN_REQUESTED` | `ClubMemberJoinRequestedEvent` | Creator/moderator recipient'larına bildirim |
| `CLUB_MEMBER_MODERATOR_ASSIGNED` | `ClubMemberModeratorAssignedEvent` | Hedef kullanıcıya moderator bildirimi |
| `CLUB_MEMBER_MODERATOR_REMOVED` | `ClubMemberModeratorRemovedEvent` | Role değişikliğini yerel `ClubMembership` kaydına taşıma |

Membership event içerikleri debate participant event'lerine paralel olarak membership id, club id, user id, user preview alanları, role, status, club title ve yalnız ilgili event'lerde `recipientUserIds` taşır. Club profile event'leri debate-service'teki yerel `Club` kaydı için title, description, rules, visibility, banner snapshot ve deleted durumunu taşır.

`debate-service` yeni club event record'larını `club.events` topic'indeki `debate-club-sync` consumer'ıyla tüketmeli. `notification-service` aynı topic'i `notification-club-sync` grubuyla, file-service ise `file-club-sync` grubuyla tüketmeli. Sosyal event'ler `social.events` üzerinden ayrı consumer gruplarına route edilmeli. Topic ve group değişikliklerinde mevcut offset'lerin yeni group'lara taşınmayacağı ve `auto.offset.reset=earliest` nedeniyle yeni group'ların mevcut topic geçmişini replay edebileceği dikkate alınmalı.

## 7. Debate entegrasyonu

### 7.1 Şema ve filtre

- `Debate` entity, request/response DTO'ları ve mapper'larda nullable `clubId` bulunur.
- `debates.club_id` nullable local FK olarak debate-service içindeki `Club` tablosuna bağlanır; cross-service FK yoktur.
- Club'a bağlı olmayan mevcut debateler değişmeden çalışacak.
- Debate listeleri geneldir; `GET /debates` ve `GET /debates/live` için Club scope'a özel filtre veya ekstra liste kısıtlaması uygulanmaz.
- Gerçek repository sorgularına göre `club_id`, `club_id + deleted` ve sıralama alanları için index eklenmiştir.
- Uygulanmış migration'lar değiştirilmez.

### 7.2 Visibility ve erişim

`DebateVisibility` değerleri `PUBLIC`, `INVITE_ONLY` ve `CLUB` olarak uygulanır.

- `clubId=null` ise mevcut public/invite-only davranışı korunur.
- `clubId` verilen debate'in creator'ı yerel `ClubMembership` kaydında `status=ACCEPTED` olan bir club member olmalıdır.
- `CLUB` scope'ta `status=ACCEPTED` club member doğrudan debate participant olarak kabul edilir.
- Club member olmayan kullanıcı private/request akışına paralel olarak `DebateParticipant.status=JOIN_REQUESTED` oluşturabilir.
- Bu debate request'ini yalnız debate creator/moderator'ı kabul veya reddedebilir. Club moderator'ı, club moderator olsa bile oda request'ini yönetemez.
- Club status'u `KICKED`, `LEFT`, `DECLINED` veya yerel `ClubMembership` kaydı bulunmayan kullanıcı active club member değildir.
- `KICKED -> LEFT` unkick sonrası kullanıcı otomatik olarak odaya alınmaz; club'a normal şekilde yeniden katıldıktan sonra club-scope debate erişebilir.
- Club membership ve Club scope kararları yerel projection üzerinden yürütülür; Club read erişimi membership veya kick durumuyla sınırlandırılmaz.

### 7.3 Debate lifecycle recipient'ları

Mevcut `DebateStartedEvent`, `DebateCompletedEvent`, `DebateCancelledEvent` ve `DebateDepletedEvent` record'larında bulunan `recipientUserIds` alanı kullanılmaya devam eder. Club snapshot alanları yalnız ihtiyaç duyulan event sözleşmesine eklenir; mevcut başlangıç event'i club id, title ve banner ref taşır. Club'sız event'lerde bu alanlar null kalır.

Club'a bağlı debate lifecycle event'i üretilirken:

```text
mevcut debate katılımcıları
    + yerel `ClubMembership` kayıtlarındaki ACCEPTED club member id'leri
    -> duplicate id'leri kaldır
    -> `recipientUserIds`
```

Club üyesi sayısı için business limit konulmayacak. Ancak mevcut `recipientUserIds` modelinin Kafka payload boyutu yüksek üyeli Club senaryosuyla test edilecek. Mevcut mekanizma kapasiteyi karşılamazsa ayrı bir RFC açılacak; bu roadmap yeni bir fan-out mekanizmasını varsayılan olarak eklemiyor.

### 7.4 `DebateDetailResponse` read model join kararı

Club bilgisi request sırasında user-service'e veya başka bir servise gidilerek join edilmeyecek. Debate-service içinde eventlerle senkronize edilen iki yerel entity ve iki read model kullanılacak:

| Katman | Kullanım |
|---|---|
| Debate-service PostgreSQL `Club` | Create/update/patch yetki kontrolü ve PostgreSQL'den dönen write response mapping'i |
| Debate-service PostgreSQL `ClubMembership` | Club üyeliği, role/status kontrolü ve lifecycle recipient listesi |
| MongoDB `DebateSessionDocument.club` | Normal detail/list read path'i için yalnız `clubId`, `title` ve `bannerRef` snapshot'ı; mevcut Club update consumer'ı ile propagation yapılır |
| Redis `LiveDebateDocument` | LIVE list/read path'inde yalnız `clubId`, `clubTitle` ve `clubBannerRef`; mevcut Club update consumer'ı ile propagation yapılır |

Mevcut kodda `GET /debates/{id}` session gövdesini MongoDB'den alır; LIVE list/read path'i Redis `LiveDebateDocument` üzerinden map edilir. Club içeren response'larda MongoDB `ClubEmbed` veya Redis'in üç alanlı Club snapshot'ı kullanılır. Redis cache source of truth değildir ve Club description, rules, visibility veya deleted alanlarını taşımaz.

MongoDB session document'ındaki `ClubEmbed` yalnız şu alanları taşır:

```text
clubId
title
bannerRef
```

Redis OM tarafında mevcut `LiveDebateDocument` düz alan yaklaşımı korunur. Club snapshot'ı `clubId`, `clubTitle` ve `clubBannerRef` alanlarıyla sınırlıdır. `ClubUpdatedEvent`, `debate-club-sync` consumer group'unda club id ile eşleşen LIVE kayıtların title ve banner alanlarını günceller; description, rules, visibility ve deleted alanları cache'e taşınmaz.

`DebateArgumentDocument`, `DebateMessageDocument`, `DebateReactionDocument`, `DebateParticipantDocument` ve `LiveParticipantDocument` içine full Club embed eklenmez. Bu document'lar zaten debate id/session scope'u üzerinden okunur; `SessionEmbed` içinde de Club alanı bulunmaz.

### 7.5 Club event sync ve indexler

Club event'lerini `ClubEventConsumer` mevcut `debate-club-sync` consumer group'unda işler. `ClubSyncService`, debate-service PostgreSQL'indeki yerel `Club` ve `ClubMembership` projection'larını günceller. `ClubUpdatedEvent` için consumer, Mongo snapshot'ı adına `SessionService`, Redis snapshot'ı adına `DebateLiveCacheService` çağırır:

1. `ClubCreatedEvent`, `ClubUpdatedEvent` ve `ClubDeletedEvent` ile yerel `Club` projection'ı güncellenir.
2. Debate oluşturma/güncelleme event'inin taşıdığı club snapshot'ı, ilgili `DebateSessionDocument.club` alanına yazılır.
3. `ClubUpdatedEvent`, `club.clubId` eşleşen Mongo session belgelerinin title ve banner alanlarını aggregation update pipeline ile günceller.
4. Aynı event, Redis OM sorgusuyla club id eşleşen LIVE kayıtların title ve banner alanlarını günceller.
5. Senkronizasyon mevcut `debate-club-sync` group offset'ini kullanır; yeni bir consumer group'u veya geçmiş event replay'i oluşturmaz. Önceden işlenmiş event'lerden kalmış eski snapshot'lar için tek seferlik backfill gerekir. Bir read model güncellemesi hata verirse event mevcut group retry/DLT politikasına girer; snapshot güncellemeleri idempotent tutulur.

`ClubEmbed` ve Redis Club alanları minimal snapshot olarak kalır. Club profilindeki title ve banner değişiklikleri event ile ilgili snapshot'lara yayılır; Club okuma ve katılım kararları snapshot'taki genişletilmiş alanlara dayanmaz.

MongoDB indexleri gerçek filtre ve sıralama sorgularıyla birlikte düzenlenmiştir. Debate session sorguları için `club.clubId`, `status` ve `createdAt` alanlarını kapsayan compound index bulunur. Redis'te Club filtresi veya genişletilmiş Club alanı tutulmadığı için Club'a özel Redis index'i yoktur.

Başlangıç kararı: Debate detail join'i için ayrıca Mongo `ClubDocument` oluşturulmayacak. `ClubEmbed`, `DebateSessionDocument` içinde snapshot olarak yeterli kabul edilecek. Ayrı collection yalnızca debate-service bağımsız club arama/browse read modelinin sahibi olursa yeniden değerlendirilecek.

## 8. Notification entegrasyonu

Mevcut notification akışları korunacak:

- Club yönetim event'leri `club.events` üzerinden `notification-club-sync` consumer'ına ayrılır.
- Sosyal notification event'leri `social.events` üzerinden `notification-social-sync` consumer'ına ayrılır.
- Debate lifecycle ve debate participant event'leri `debate.events` üzerinden `notification-debate-sync` consumer'ına ayrılır.
- `NotificationEventSyncService`, mevcut `__EventId__` header'ını ve source event + recipient idempotency kontrolünü kullanmaya devam eder.
- `recipientUserIds` notification payload'ına serialize edilmez; mevcut write-only/recipient dışı event davranışı korunur.

İlk notification matrisi:

| Olay | Recipient | Notification |
|---|---|---|
| Club join request | Creator + active moderator'lar | Evet |
| Join request kabul/ret | Başvuru sahibi | Evet |
| Club invite | Invite edilen kullanıcı | Evet |
| Moderator assigned/removed | Rolü değişen kullanıcı | Evet |
| Member kicked | Etkilenen kullanıcı | Evet |
| Member left | Gerekirse mevcut ürün kararıyla | Varsayılan hayır |
| Member unkicked | Etkilenen kullanıcı | Hayır |
| Club'a bağlı debate lifecycle | Debate katılımcıları + `ACCEPTED` club member'lar | Evet, deduplicated |

Notification preview'ları event'ten gelen club title, club id, debate title/id, actor/target user preview ve status alanlarıyla oluşturulmalı. Notification consumer user-service veya debate-service'e senkron API çağrısı yapmamalı.

## 9. Banner ve file-service entegrasyonu

Banner için mevcut profile-picture akışı referans alınacak:

```text
presigned upload URL
    -> client doğrudan S3'e yükler
    -> confirm endpoint'i S3 HEAD ile doğrular
    -> club_banner_metadata status COMPLETED + outbox
    -> Debezium CDC
    -> banner uploaded event
    -> user-service club banner ref günceller
```

Mevcut file-service profile-picture metadata'sı doğrudan user'a bağlıdır (`user_id`, `object_key`, `FileStatus`). Bu yüzden `user_id` alanını club id gibi sessizce kullanmak doğru kabul edilmeyecek.

Club banner için file-service içinde profile-picture tablosundan ayrı `ClubBannerMetadata` entity/table'ı tutulur. Bu tabloda `club_id`, `object_key`, `status` ve audit alanları bulunur; `club_id` user-service'e ait olduğu için cross-service FK kurulmaz.

Profile-picture ve club-banner metadata cleanup işlemleri tek `FileCleanupScheduler` tarafından yürütülür. Club için ikinci scheduler yoktur. Banner event'i mevcut profile-picture event/consumer düzenine paralel çalışır; ayrı bir publish mekanizması eklenmez.

## 10. Uygulama fazları

### Phase 0 — Mevcut kod ve karar envanteri ✅

- `ParticipantStatus`, participant service transition'ları ve debate moderator authorization akışı belgelenmiştir.
- `OutboxHelper`, `EventType`, outbox migration, Debezium EventRouter, `__EventId__` header ve mevcut topic/group değerleri çıkarılmıştır.
- `club.events` içindeki debate, file ve notification Club consumer'ları ile `social.events` içindeki social consumer'lar doğrulanmıştır.
- `recipientUserIds` üretim noktası, notification idempotency ve recipient payload sınırı için test kapsamı eklenmiştir.
- `ClubBannerMetadata`, presigned flow ve mevcut `FileCleanupScheduler` ile ortak cleanup yolu doğrulanmıştır.
- Club listesi için ayrı debate filtresi eklenmemiş, `CLUB` visibility uygulanmıştır.
- LIVE response Club snapshot'ının `LiveDebateDocument` üzerinde id, title ve banner ile sınırlı olduğu doğrulanmıştır.
- MongoDB `debate_sessions` için Club, status ve createdAt alanlarını kapsayan compound index eklenmiştir.

Çıkış kriteri: Gerçek mevcut kodla uyumlu Club kapsamı ve event sözleşmesi karşılanmıştır.

### Phase 1 — User-service Club ve Membership ✅

- `Club` ve `ClubMembership` entity/repository/mapper/service/controller katmanları eklendi.
- Membership status enum'u participant lifecycle ile paralel uygulandı.
- Club, membership, status ve gerekli index/unique constraint migration'ları eklendi.
- Public/private join, invite, request, accept/decline, kick/unkick, role ve soft delete uygulandı.
- Creator/moderator authorization ile creator'ın leave/delete kuralları test edildi.

Çıkış kriteri: User-service, ayrı request/invitation entity'si olmadan club source of truth olarak tutarlı çalışır.

### Phase 2 — Mevcut Kafka outbox genişletmesi ✅

- User-service `EventType` enum'una Club event class'ları eklendi.
- `OutboxHelper` mevcut genel metodu ile `aggregateType=club`, `aggregateId=clubId` kullanır.
- Club ve membership değişikliği aynı transaction içinde outbox'a yazılır.
- Gerekli debate event'lerine Club snapshot alanları eklendi.
- Debate-service `ClubEventConsumer` event'i servis seviyesindeki `ClubSyncService`'e aktarır; notification consumer'ı mevcut topic/error flow'unu kullanır.
- Serialization, key, header, duplicate, retry ve DLT testleri eklendi.

Çıkış kriteri: Yeni bir Kafka mekanizması olmadan club değişiklikleri `club.events` üzerinden güvenilir biçimde tüketilir.

### Phase 3 — Debate local Club entity'leri ve şema ✅

- Debate-service `Club`/`ClubMembership` tabloları ve idempotent event sync servisi eklendi.
- Club deleted/status/role/membership bilgileri yerel entity'lerde tutulur.
- Nullable `debates.club_id`, yerel Club FK'si, `CLUB` visibility ve gerekli index migration'ları eklendi.
- `DebateSessionDocument` içine `ClubEmbed`, `LiveDebateDocument` içine yalnız id/title/banner alanları eklendi.
- `ClubUpdatedEvent` yerel `Club` projection'ına ek olarak MongoDB session ve Redis LIVE club snapshot'larını günceller.
- `club.clubId`, status ve createdAt alanlarını kapsayan MongoDB index eklendi.
- DTO, mapper ve repository değişiklikleri uygulandı; debate listeleri genel kaldı.

Çıkış kriteri: Debate-service user-service'e REST çağrısı yapmadan club erişim kararını verebilir; club'sız debate regresyonu yoktur.

### Phase 4 — Club-aware debate ve request ayrımı ✅

- Accepted Club member'ın Club üzerinden debate açması uygulanır.
- `CLUB` scope direct join davranışı uygulanır.
- Accepted olmayan kullanıcının request'i `DebateParticipant` üzerinde tutulur.
- Debate request kararı debate creator/moderator'ına bırakılır; Club moderator'ı bu akışa dahil edilmez.
- Club read erişimi membership/kick durumundan bağımsızdır; kick yalnız doğrudan katılımı etkiler.

### Phase 5 — Notification ve lifecycle merge ✅

- Club management event'leri notification mapping'e eklendi.
- Unkick için notification mapping eklenmedi.
- Debate lifecycle event'lerinde participant + accepted Club member recipient merge/dedup uygulanır.
- Club update event'i mevcut `debate-club-sync` consumer group'unda PostgreSQL `Club` projection'ını, MongoDB `ClubEmbed` snapshot'larını ve Redis LIVE cache snapshot'larını günceller.
- Inbox idempotency, WebSocket event mapping ve recipient listesi test edildi.

### Phase 6 — Banner ve rollout ✅

- Ayrı `ClubBannerMetadata` tablosu ve mevcut `FileCleanupScheduler` ile ortak cleanup yolu uygulandı.
- Presigned upload, confirm, cleanup ve banner event bridge test edildi.
- Club'sız debate ve notification akışları korunur.
- Event retry, DLT, duplicate event ve payload davranışları mevcut Kafka standardı ile doğrulanır.
- Club debate yaratma ve `CLUB` scope mevcut endpoint'lerle kullanıma açıktır; ayrı feature flag gerektirmez.

## 11. Test kapsamı

- `ClubMembershipStatus` transition ve `ClubMembership` unique constraint testleri
- Public/private join, invite, accept/decline, leave, kick/unkick testleri
- `KICKED -> LEFT` unkick sonrası yeniden join davranışı
- Creator/moderator aynı yetki seti ve creator-only soft delete testleri
- Soft-deleted Club'ın user-service aktif işlemlerinden çıkarılması; mevcut Club/debate kayıtlarının fiziksel olarak korunması
- Outbox transaction, `aggregateid`, `aggregatetype=club`, event record serialization ve `__EventId__` header testleri
- Debate local `Club`/`ClubMembership` replay/idempotency ve `ClubEventConsumer`/`ClubSyncService` testleri
- Nullable `clubId`, `CLUB` visibility, genel debate listesi ve index sorgu testleri
- `DebateSessionDocument.club` snapshot yazımı, club update aggregation pipeline'ı ve Redis LIVE snapshot senkronizasyonu doğrulanır
- LIVE response'un `LiveDebateDocument` içindeki yalnız id/title/banner cache sözleşmesine uygunluğu test edilir
- Club ve Club-scope debate read erişiminin membership/kick durumundan bağımsız olduğu test edilir
- Club update sonrası Mongo `ClubEmbed` ve Redis LIVE cache'in güncellendiği doğrulanır
- Club request ile debate participant request'inin ayrı authorization testleri
- Participant + club member recipient merge, deduplication ve notification inbox idempotency testleri
- Unkick event'inin yerel `ClubMembership` kaydını güncellemesi ve notification üretmemesi
- Banner presigned flow, `ClubBannerMetadata` status, tek scheduler cleanup ve profile-picture event uyumluluk testleri
- Büyük club recipient listesi için Kafka payload sınırı/performance testi

Build ve test doğrulaması proje kuralına uygun olarak yalnızca `scripts/dev.sh` üzerinden yapılmalı; her fazda en dar ilgili servis ve test pattern'i seçilmeli.

## 12. Kapatılan kararlar

1. Club-scope visibility değeri `CLUB` olarak uygulanmıştır.
2. Debate listeleri genel kalır; `GET /debates` ve `GET /debates/live` için Club filtresi veya ekstra Club scope kısıtlaması yoktur.
3. Moderator invite'inde hedef membership satırı `role=MODERATOR, status=INVITED` olabilir; kabul adımı mevcut membership accept endpoint'iyle yürür.
4. Club soft delete mevcut Club ve debate satırlarını fiziksel olarak silmez. User-service aktif Club işlemlerinde silinmiş Club'ı dışarıda bırakır; kullanıcı hesabı silinince Club kaydı açık kalır.
5. Ayrı Mongo `ClubDocument` yoktur. `ClubEmbed` ve Redis LIVE Club alanları yalnız id, title ve banner snapshot'ı taşır; `ClubUpdatedEvent` bu minimal snapshot'ları günceller.

Bu kararlar ve fazlar uygulanmıştır. Ayrıntılı endpoint, event, error code ve cache sözleşmeleri için `docs/api-docs/05-clubs.md` ve servis kılavuzları esas alınır.
