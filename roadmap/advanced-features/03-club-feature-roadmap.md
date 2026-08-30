# Club Feature Roadmap

Durum: Planlama aşaması

Bu doküman yalnızca mimari planı ve uygulama sırasını tanımlar. Bu revizyonda production kodu, migration veya mevcut davranış değiştirilmez.

## 1. Kesinleşen temel kararlar

- Yeni bir `club-service` oluşturulmayacak.
- Club profili, üyelik ve club yönetimi `user-service` içindeki `club` sub-package'lerinde tutulacak.
- `user-service` club ve membership source of truth'u olacak.
- `debate-service`, mevcut Kafka/CDC standardı ile `Club` ve `ClubMembership` entity/table'larının yerel kopyalarını tutacak.
- Debate ile user-service'teki club arasında cross-service foreign key oluşturulmayacak. `debates.club_id` nullable olacak ve debate-service PostgreSQL'indeki yerel `clubs.club_id` alanına FK ile bağlanacak.
- Club üyelik başvurusu ve daveti için `ClubJoinRequest` veya `ClubInvitation` entity/table oluşturulmayacak.
- Üyelik lifecycle'ı, debate participant lifecycle'ını taklit eden tek `ClubMembership.status` alanında tutulacak.
- Club hard delete edilmeyecek. Club `BaseEntity.deleted=true` ile soft delete edilecek; soft-deleted club ve içerikleri kullanıcıya gösterilmeyecek.
- Creator ve moderator aynı club yönetim yetkilerine sahip olacak. Tek fark, club'ı soft delete etme yetkisinin yalnızca creator'da olmasıdır.
- Creator club'dan ayrılamaz; club'ı soft delete edebilir.
- Unkick işlemi `KICKED -> LEFT` status geçişidir. Kullanıcı otomatik olarak active member yapılmaz; normal join akışıyla tekrar katılabilir.
- Unkick için kullanıcıya notification gönderilmeyecek.
- Debate içindeki `JOIN_REQUESTED` ile club içindeki `JOIN_REQUESTED` ayrı lifecycle'lardır. Club moderator'ı debate join request'lerini yönetemez; oda creator/moderator'ı yönetir.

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
| `debate-service` | Club genel bilgilerinin ve membership'lerin yerel `Club`/`ClubMembership` kayıtları, nullable `club_id`, club filtresi, club-scope oda erişimi ve lifecycle recipient merge'ü |
| `notification-service` | Mevcut user/debate consumer kalıplarıyla club yönetimi ve club'a bağlı debate lifecycle notification'ları |
| `file-service` | Banner için presigned upload, metadata, S3 lifecycle ve profile-picture akışına paralel event üretimi |

Servisler arası senkron REST kullanılmayacak. Debate-service, club üyeliği ve club silinme durumunu yerel `Club`/`ClubMembership` kayıtlarından okuyacak. Event senkronizasyonu henüz tamamlanmadıysa güvenli varsayılan deny uygulanacak.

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

`user-service` canonical club kaydının yanında, `debate-service` aynı alanları taşıyan yerel bir `Club` entity/table'ı tutacaktır. Club silme işleminde satır fiziksel olarak silinmeyecek. `deleted=true` olduktan sonra:

- Club listeleme ve profil endpoint'leri club'ı döndürmeyecek.
- Debate-service yerel `Club` kaydı club'ın silinmiş durumunu taşıyacak.
- Club'a bağlı debateler fiziksel olarak korunabilecek, ancak club filtrelerinde ve normal kullanıcı erişiminde gösterilmeyecek.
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
- `Debate` entity'sinde club ilişkisi `@ManyToOne(fetch = FetchType.LAZY)` ile tutulacak. Ayrı bir explicit join sorgusu bu kararın parçası değildir.
- Club soft delete edildiğinde local `Club` satırı korunur; debate geçmişinin silinmemesi için `ON DELETE CASCADE` kullanılmayacak.

## 5. Club API ve yetki sınırı

Endpoint isimleri mevcut controller konvansiyonları incelendikten sonra kesinleştirilecek; işlevsel olarak aşağıdaki yüzey yeterlidir:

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

Mevcut `user-service.kafka.outbox.OutboxHelper` zaten şu genel çağrıyı destekliyor:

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
- Consumer'ın ihtiyaç duyduğu club/member/profile preview alanları event record'unda açıkça taşınacak.
- Debezium consumer'ları enrichment için MongoDB'ye veya başka bir servise gitmeyecek.
- Mevcut `DefaultErrorHandler`, üç retry, iki saniye backoff ve DLT davranışı korunacak.
- Yeni event'ler bilinmeyen event'leri yok sayan mevcut `@KafkaHandler(isDefault=true)` davranışıyla geriye dönük uyumlu olacak.

Önerilen debate-paralel event isimleri:

| EventType | Event record | Kullanım |
|---|---|---|
| `CLUB_CREATED` | `ClubCreatedEvent` | Yerel `Club` kaydı oluşturma |
| `CLUB_UPDATED` | `ClubUpdatedEvent` | Yerel `Club` snapshot güncelleme |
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

Membership event içerikleri debate participant event'lerine paralel olmalı: membership id, club id, user id, user preview alanları, role, status, club title ve yalnız ilgili event'lerde `recipientUserIds`. Club profile event'leri debate-service'teki yerel `Club` kaydı için title, description, rules, visibility, banner snapshot ve deleted durumunu taşımalı.

`debate-service` yeni club event record'larını `club.events` topic'indeki `debate-club-sync` consumer'ıyla tüketmeli. `notification-service` aynı topic'i `notification-club-sync` grubuyla, file-service ise `file-club-sync` grubuyla tüketmeli. Sosyal event'ler `social.events` üzerinden ayrı consumer gruplarına route edilmeli. Topic ve group değişikliklerinde mevcut offset'lerin yeni group'lara taşınmayacağı ve `auto.offset.reset=earliest` nedeniyle yeni group'ların mevcut topic geçmişini replay edebileceği dikkate alınmalı.

## 7. Debate entegrasyonu

### 7.1 Şema ve filtre

- `Debate` entity, request/response DTO'ları ve mapper'lara nullable `clubId` eklenecek.
- `debates.club_id` yeni Flyway migration ile nullable eklenecek ve debate-service içindeki `Club` tablosuna yerel FK verilecek; cross-service FK olmayacak.
- Club'a bağlı olmayan mevcut debateler değişmeden çalışacak.
- Club debate listeleme için mevcut genel listeye `clubId` filtresi veya mevcut URL konvansiyonuna uygun `club/{clubId}/debates` endpoint'i eklenebilir.
- Gerçek repository sorgularına göre `club_id`, `club_id + deleted` ve sıralama alanları için index eklenecek.
- Uygulanmış migration'lar değiştirilmeyecek.

### 7.2 Visibility ve erişim

Mevcut `DebateVisibility` değerleri `PUBLIC` ve `INVITE_ONLY`. Bunlara yeni `CLUB` scope'u eklenmesi planlanıyor.

- `clubId=null` ise mevcut public/invite-only davranışı korunur.
- `clubId` verilen debate'in creator'ı yerel `ClubMembership` kaydında `status=ACCEPTED` olan bir club member olmalıdır.
- `CLUB` scope'ta `status=ACCEPTED` club member doğrudan debate participant olarak kabul edilir.
- Club member olmayan kullanıcı private/request akışına paralel olarak `DebateParticipant.status=JOIN_REQUESTED` oluşturabilir.
- Bu debate request'ini yalnız debate creator/moderator'ı kabul veya reddedebilir. Club moderator'ı, club moderator olsa bile oda request'ini yönetemez.
- Club status'u `KICKED`, `LEFT`, `DECLINED` veya yerel `ClubMembership` kaydı bulunmayan kullanıcı active club member değildir.
- `KICKED -> LEFT` unkick sonrası kullanıcı otomatik olarak odaya alınmaz; club'a normal şekilde yeniden katıldıktan sonra club-scope debate erişebilir.
- Club soft-deleted ise club'a bağlı debate yaratma, filtreleme, join ve normal kullanıcı okuması kapatılır.

### 7.3 Debate lifecycle recipient'ları

Mevcut `DebateStartedEvent`, `DebateCompletedEvent`, `DebateCancelledEvent` ve `DebateDepletedEvent` record'larında bulunan `recipientUserIds` alanı kullanılmaya devam edecek. Club'a bağlı event record'larına nullable `clubId` ve gerekiyorsa güvenli club title snapshot'ı additive alan olarak eklenecek; club'sız event'lerde bu alan null kalacak.

Club'a bağlı debate lifecycle event'i üretilirken:

```text
mevcut debate katılımcıları
    + yerel `ClubMembership` kayıtlarındaki ACCEPTED club member id'leri
    -> duplicate id'leri kaldır
    -> recipientUserIds
```

Club üyesi sayısı için business limit konulmayacak. Ancak mevcut `recipientUserIds` modelinin Kafka payload boyutu yüksek üyeli club senaryosuyla test edilecek. Mevcut mekanizma kapasiteyi karşılamazsa ayrı bir RFC açılacak; bu roadmap yeni bir fan-out mekanizmasını varsayılan olarak eklemiyor.

### 7.4 `DebateDetailResponse` read model join kararı

Club bilgisi request sırasında user-service'e veya başka bir servise gidilerek join edilmeyecek. Debate-service içinde eventlerle senkronize edilen iki yerel entity ve iki read model kullanılacak:

| Katman | Kullanım |
|---|---|
| Debate-service PostgreSQL `Club` | Create/update/patch yetki kontrolü ve PostgreSQL'den dönen write response mapping'i |
| Debate-service PostgreSQL `ClubMembership` | Club üyeliği, role/status kontrolü ve lifecycle recipient listesi |
| MongoDB `DebateSessionDocument.club` | Normal detail/list read path'i için full club snapshot; club update event'iyle propagation yapılmayacak |
| Redis `LiveDebateDocument` | Club propagation kapsamı dışında; LIVE cache club detail'in source of truth'u değil |

Mevcut kodda `GET /debates/{id}` session gövdesini MongoDB'den alır; LIVE durumda Redis yalnızca participant ve side count'larına dahil olur. Buna karşılık LIVE list/read path'i `LiveDebateDocument` üzerinden map edilir. Club içeren `DebateDetailResponse` MongoDB'deki `ClubEmbed` üzerinden üretilecektir. Redis'ten doğrudan dönen LIVE response club detayını garanti etmeyecek; aksi bir ürün kararı verilirse club snapshot'ının update propagation olmadan stale kalacağı kabul edilmelidir.

MongoDB session document'ına response seviyesinde bir `ClubEmbed` eklenmeli:

```text
clubId
title
description
rules
bannerRef veya bannerUrl
visibility
deleted
```

Redis OM tarafında mevcut `LiveDebateDocument` düz alan yaklaşımı korunmalı. Club detail alanları Redis'e eklenmeyecek ve `ClubUpdatedEvent`/`ClubDeletedEvent` ile Redis update veya invalidation yapılmayacak. LIVE response ileride club detail döndürmek isterse bu, ayrı bir cache tutarlılığı kararı olarak ele alınmalı.

`DebateArgumentDocument`, `DebateMessageDocument`, `DebateReactionDocument`, `DebateParticipantDocument` ve `LiveParticipantDocument` içine full club embed eklenmeyecek. Bu document'lar zaten debate id/session scope'u üzerinden okunuyor. `SessionEmbed` içine yalnızca child-level club filtresi gerçekten gerekirse `clubId` eklenebilir.

### 7.5 Club event sync ve indexler

Club event'leri için `ClubEventHandler` yalnızca debate-service PostgreSQL'indeki yerel entity'leri güncellemelidir:

1. `ClubCreatedEvent`, `ClubUpdatedEvent` ve `ClubDeletedEvent` ile yerel `Club` kaydı güncellenir.
2. Debate oluşturma/güncelleme event'inin taşıdığı club snapshot'ı, ilgili `DebateSessionDocument.club` alanına yazılır.
3. `ClubUpdatedEvent` veya `ClubDeletedEvent` sonrasında MongoDB `updateMulti` çalıştırılmaz; mevcut `ClubEmbed` snapshot'ı bilinçli olarak propagation edilmez.
4. Redis'teki LIVE cache'e club update veya invalidation uygulanmaz.

`ClubEmbed` bu nedenle oluşturulma/güncellenme anındaki snapshot'tır; club profilindeki sonraki değişiklikler Mongo detail document'ına otomatik yansıtılmaz. Soft-deleted club erişim ve listeleme kararları snapshot'a güvenmemeli, güncel yerel `Club.deleted` kaydı üzerinden kontrol edilmelidir.

MongoDB indexleri gerçek filtre ve sıralama sorgularıyla birlikte yeniden gözden geçirilmeli. Club filtresi için en azından `club.clubId` ve kullanılan `status/createdAt` alanlarının birlikte sorgulanıp sorgulanmadığı incelenmeli; uygun compound index yeni index tanımıyla eklenmeli. `club.deleted` snapshot alanı propagation edilmeyeceği için güncel silinme kontrolünün tek kaynağı olarak kullanılmamalı. Redis'te club filtresi veya club alanı tutulmayacağı için club'a özel Redis index'i eklenmeyecek.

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

Club banner için file-service içinde profile-picture tablosundan ayrı `ClubBannerMetadata` entity/table'ı tutulacak. Bu tabloda en az `club_id`, `object_key`, `status` ve audit alanları bulunacak; `club_id` user-service'e ait olduğu için cross-service FK kurulmayacak.

Profile-picture ve club-banner metadata cleanup işlemleri tek `FileCleanupScheduler` tarafından yürütülecek. Club için ikinci scheduler oluşturulmayacak. Banner event'i için mevcut profile-picture event/consumer düzeni taklit edilecek, ayrı bir publish mekanizması eklenmeyecek.

## 10. Uygulama fazları

### Phase 0 — Mevcut kod ve karar envanteri

- `ParticipantStatus`, participant service transition'ları ve debate moderator authorization akışı belgelenir.
- `OutboxHelper`, `EventType`, outbox migration, Debezium EventRouter, `__EventId__` header ve mevcut topic/group değerleri çıkarılır.
- `club.events` içindeki debate, file ve notification club consumer'ları ile `social.events` içindeki social consumer'lar doğrulanır.
- `recipientUserIds` üretim noktası, notification idempotency ve yüksek recipient payload sınırı ölçülür.
- `ClubBannerMetadata`, presigned flow ve mevcut `FileCleanupScheduler` ile ortak cleanup sorguları doğrulanır.
- Club list/filter endpoint'i ve `CLUB` visibility adı kesinleştirilir.
- LIVE response'un club detail içermediği ve `LiveDebateDocument`'ın club read modeline dönüştürülmediği doğrulanır.
- MongoDB `debate_sessions` club filtresi, soft-delete filtresi ve sıralama sorguları gözden geçirilerek compound index taslağı hazırlanır.

Çıkış kriteri: Varsayılan Kafka veya file-service tasarımı değil, gerçek mevcut kodla uyumlu net bir ADR seti bulunmalı.

### Phase 1 — User-service Club ve Membership

- `Club` ve `ClubMembership` entity/repository/mapper/service/controller katmanları eklenir.
- Membership status enum'u participant lifecycle ile paralel uygulanır.
- Club, membership, status ve gerekli index/unique constraint migration'ları eklenir.
- Public/private join, invite, request, accept/decline, kick/unkick, role ve soft delete uygulanır.
- Creator/moderator authorization ile creator'ın leave/delete kuralları test edilir.

Çıkış kriteri: User-service, ayrı request/invitation entity'si olmadan club source of truth olarak tutarlı çalışır.

### Phase 2 — Mevcut Kafka outbox genişletmesi

- User-service `EventType` enum'una club event class'ları eklenir.
- `OutboxHelper` mevcut genel overload'ı ile `aggregateType=club`, `aggregateId=clubId` kullanacak şekilde genişletilir.
- Club ve membership değişikliği aynı transaction içinde outbox'a yazılır.
- Debate create/update/lifecycle event'lerine gerekli nullable `clubId` ve club snapshot alanları eklenir.
- Debate-service `ClubEventHandler` ve notification user consumer'ı mevcut topic/handler/error flow'u taklit eder.
- Serialization, key, header, duplicate, retry ve DLT testleri eklenir.

Çıkış kriteri: Yeni bir Kafka mekanizması olmadan club değişiklikleri `user.events` üzerinden güvenilir biçimde tüketilir.

### Phase 3 — Debate local Club entity'leri ve şema

- Debate-service `Club`/`ClubMembership` tabloları ve idempotent event handler eklenir.
- Club deleted/status/role/membership bilgileri yerel entity'lerde tutulur.
- Nullable `debates.club_id`, yerel Club FK'si, `CLUB` visibility ve gerekli index migration'ları eklenir.
- `DebateSessionDocument` içine debate oluşturma/güncelleme event'inden gelen `ClubEmbed` eklenir; `LiveDebateDocument` içine club alanı eklenmez.
- Club event'lerinin yerel `Club` entity'sini güncellemesi eklenir; MongoDB `ClubEmbed` veya Redis için club update propagation eklenmez.
- `club.clubId` ve kullanılan debate status/sıralama alanları için gözden geçirilen MongoDB index'leri eklenir.
- DTO/mapper/repository/list filter değişiklikleri yapılır.

Çıkış kriteri: Debate-service user-service'e REST çağrısı yapmadan club erişim kararını verebilir; club'sız debate regresyonu yoktur.

### Phase 4 — Club-aware debate ve request ayrımı

- Active club member'ın club üzerinden debate açması uygulanır.
- `CLUB` scope direct join davranışı uygulanır.
- Member olmayan kullanıcının request'i `DebateParticipant` üzerinde tutulur.
- Debate request kararı debate creator/moderator'ına bırakılır; club moderator'ı bu akışa dahil edilmez.
- Club soft delete, kicked/left membership ve event senkronizasyon gecikmesi senaryoları test edilir.

### Phase 5 — Notification ve lifecycle merge

- Club management event'leri notification mapping'e eklenir.
- Unkick için notification mapping eklenmez.
- Debate lifecycle event'lerinde participant + active club member recipient merge/dedup uygulanır.
- Club update event'inin PostgreSQL `Club` kaydını güncellediği; MongoDB `ClubEmbed` ve Redis LIVE cache'in güncellenmediği doğrulanır.
- Inbox idempotency, WebSocket event mapping ve yüksek recipient sayısı test edilir.

### Phase 6 — Banner ve rollout

- Ayrı `ClubBannerMetadata` tablosu ve mevcut `FileCleanupScheduler` ile ortak cleanup yolu uygulanır.
- Presigned upload, confirm, cleanup ve banner event bridge test edilir.
- Önce shadow entity-sync/consumer doğrulaması yapılır; mevcut club'sız debate ve notification akışları korunur.
- Event senkronizasyon gecikmesi, DLT, duplicate event, soft-deleted club visibility ve payload boyutu metrikleri eklenir.
- Club debate yaratma ve `CLUB` scope feature flag ile kademeli açılır.

## 11. Test kapsamı

- `ClubMembershipStatus` transition ve `ClubMembership` unique constraint testleri
- Public/private join, invite, accept/decline, leave, kick/unkick testleri
- `KICKED -> LEFT` unkick sonrası yeniden join davranışı
- Creator/moderator aynı yetki seti ve creator-only soft delete testleri
- Soft-deleted club ve club'a bağlı debate'lerin kullanıcıya görünmemesi
- Outbox transaction, `aggregateid`, `aggregatetype=club`, event record serialization ve `__EventId__` header testleri
- Debate local `Club`/`ClubMembership` replay/idempotency ve `ClubEventHandler` testleri
- Nullable `clubId`, `CLUB` visibility, club filter ve index sorgu testleri
- `DebateSessionDocument.club` snapshot yazımı, soft-deleted club filtreleri ve Mongo `updateMulti` kullanılmadığı doğrulanır
- LIVE response'un club detail içermeyen `LiveDebateDocument` cache sözleşmesine uygunluğu test edilir
- Club update sonrası Mongo `ClubEmbed` ve Redis LIVE cache'in otomatik güncellenmediği doğrulanır
- Club request ile debate participant request'inin ayrı authorization testleri
- Participant + club member recipient merge, deduplication ve notification inbox idempotency testleri
- Unkick event'inin yerel `ClubMembership` kaydını güncellemesi ve notification üretmemesi
- Banner presigned flow, `ClubBannerMetadata` status, tek scheduler cleanup ve profile-picture event uyumluluk testleri
- Büyük club recipient listesi için Kafka payload sınırı/performance testi

Build ve test doğrulaması proje kuralına uygun olarak yalnızca `scripts/dev.sh` üzerinden yapılmalı; her fazda en dar ilgili servis ve test pattern'i seçilmeli.

## 12. Uygulamaya başlamadan kapatılacak son kararlar

1. Yeni visibility enum değeri kesin olarak `CLUB` mı olacak, yoksa mevcut terminolojiye uygun başka bir isim mi kullanılacak?
2. Club filter için mevcut debate liste endpoint'ine `clubId` parametresi mi, yoksa ayrı bir club-debate endpoint'i mi kullanılacak?
3. Moderator invite'inde hedef membership satırı `role=MODERATOR, status=INVITED` olarak mı oluşturulacak ve kabul adımı hangi endpoint ile yapılacak?
4. Club soft delete sonrası mevcut debateler yalnızca gizlenecek mi, yoksa ayrıca `CANCELLED`/başka bir debate state'e mi taşınacak? İlk varsayım: fiziksel olarak korunur ve kullanıcıya gösterilmez.
5. Ayrı Mongo `ClubDocument` başlangıç kapsamına alınmayacak; `ClubEmbed` propagation yapılmayacak. Yalnızca bağımsız club browse ihtiyacı ortaya çıkarsa yeniden değerlendirilecek.

Bu kararlar kapatıldıktan sonra ilk gerçek uygulama session'ı Phase 1'den önce yalnızca Phase 0 kod/sözleşme envanteri ve ADR'lerle başlatılmalı; bu roadmap revizyonu herhangi bir production davranışı uygulamaz.
