# Club ve Club-Scope Debate

Club özelliği tek bir servis yerine user-service merkezli ve event-driven olarak çalışır. Club erişimi, üyelik lifecycle'ı, debate entegrasyonu, banner dosyaları ve notification akışları bu dokümanda birlikte tanımlanır.

## Kapsam ve servis sınırları

| Servis | Sorumluluk |
|--------|------------|
| user-service | Canonical Club ve ClubMembership kayıtları, üyelik lifecycle'ı ve club event üretimi |
| debate-service | Club ve ClubMembership'in local projection'ı, debate üzerindeki nullable local `club_id`, CLUB scope ve lifecycle recipient merge'i |
| file-service | Club banner metadata'sı, presigned upload/confirm/delete, S3 cleanup ve banner event üretimi |
| notification-service | Seçili club event'lerini kişisel notification inbox'ına yazma ve WebSocket delivery |

Servisler arasında senkron REST çağrısı yoktur. User ve club kimlikleri servisler arasında plain `Integer` olarak taşınır. Debate-service içindeki `debates.club_id`, yalnızca aynı servisteki local `clubs` tablosuna FK'dir.

## Club görünürlüğü ve üyelik

Club `PUBLIC` veya `PRIVATE` olabilir. Her iki görünürlükte de club listesi ve club profili tüm kullanıcılar tarafından okunabilir; `PRIVATE` yalnızca katılım davranışını değiştirir.

| Durum | `POST /clubs/{clubId}/join` sonucu |
|-------|------------------------------------|
| PUBLIC | `ACCEPTED` membership |
| PRIVATE | `JOIN_REQUESTED` membership |

Membership, ayrı request veya invitation tablosu olmadan `ClubMembership.status` üzerinden yönetilir. Kullanılan status değerleri `INVITED`, `JOIN_REQUESTED`, `ACCEPTED`, `DECLINED`, `KICKED` ve `LEFT` değerleridir.

- Creator membership'i `CREATOR` ve `ACCEPTED` olarak başlar.
- Creator ve kabul edilmiş moderator club yönetebilir.
- Creator club'dan ayrılamaz ve yalnızca creator club'ı soft-delete edebilir.
- `KICKED -> LEFT` unkick işlemi kullanıcıyı otomatik olarak tekrar active member yapmaz.
- Club'tan kicklenen kullanıcı club profilini ve genel debate listelerini okuyabilir; üyeliği `ACCEPTED` olmadığı için CLUB debate detayını yalnız accepted debate participant olarak okuyabilir. Debate join request gönderebilir veya debate'e davet edilebilir.

## User-service Club API

| Method | Endpoint | Açıklama |
|--------|----------|----------|
| POST | `/clubs` | Club oluşturur; creator membership'i oluşturulur |
| GET | `/clubs` | Soft-delete edilmemiş tüm club'ları sayfalar |
| GET | `/clubs/search?query={query}` | Başlıkta eşleşen aktif club'ları sayfalar |
| GET | `/clubs/participated?userId={userId}` | Kullanıcının aktif `ACCEPTED` üyeliği bulunan club'ları isteğe bağlı `role` parametresine göre sayfalar |
| GET | `/clubs/{clubId}` | Club profilini döner; membership gerekmez |
| PATCH | `/clubs/{clubId}` | Creator tarafından club profilini günceller |
| DELETE | `/clubs/{clubId}` | Creator tarafından soft-delete eder |
| POST | `/clubs/{clubId}/join` | Public join veya private join request |
| POST | `/clubs/{clubId}/members/invite` | Creator/moderator invite'i; yeni membership `MEMBER` + `INVITED` olur |
| GET | `/clubs/{clubId}/members/invite-search?query={query}` | Creator/moderator için davet edilebilir kullanıcı araması |
| POST | `/clubs/{clubId}/members/accept` | Authenticated kullanıcının kendi `INVITED` membership'ini kabul etmesi |
| POST | `/clubs/{clubId}/members/approve/{userId}` | Creator/moderator tarafından `JOIN_REQUESTED` membership onayı |
| POST | `/clubs/{clubId}/members/decline` | Authenticated kullanıcının kendi `INVITED` membership'ini reddetmesi |
| GET | `/clubs/{clubId}/members/me` | Authenticated kullanıcının üyelik rolünü ve durumunu döndürür |
| DELETE | `/clubs/{clubId}/members/me` | Creator dışındaki accepted üye club'tan ayrılır |
| POST | `/clubs/{clubId}/members/{userId}/kick` | Accepted üyeyi kickler |
| POST | `/clubs/{clubId}/members/{userId}/unkick` | Kicked üyeyi `LEFT` durumuna alır |
| POST | `/clubs/{clubId}/members/{userId}/moderator` | Accepted üyeye moderator rolü verir |
| DELETE | `/clubs/{clubId}/members/{userId}/moderator` | Moderator rolünü kaldırır |
| GET | `/clubs/{clubId}/members` | Tüm authenticated kullanıcılar için opsiyonel status ve role filtreli üyelik listesi; silinmiş kullanıcılar hariç |

Club oluşturma ve güncelleme formu limitleri:

| Alan | Üst sınır | İstemci davranışı |
|------|-----------|------------------|
| `title` | 80 karakter | Zorunlu; metin alanında sayaç gösterin. |
| `description` | 400 karakter | İsteğe bağlı; kısa açıklama alanında sayaç gösterin. |
| `rules` | 800 karakter | İsteğe bağlı; kurallar alanında sayaç gösterin ve metni gerektiğinde açılır gösterin. |

Create ve update body'lerinde aynı sınırlar geçerlidir. İstemci `maxlength` değerlerini bu limitlerle eşleştirmeli ve limit yaklaşırken kalan karakter sayısını göstermelidir.

`/clubs/search` için `query` 2–50 karakter olmalıdır ve yalnızca `title` alanında case-insensitive içerik eşleşmesi aranır. Her iki liste endpoint'i Spring Pageable'ın `page`, `size` ve `sort` parametrelerini kabul eder; varsayılan sayfa boyutu 20'dir ve servis üst sınırı 50'dir. `/clubs` ve `/clubs/search` için `sort=memberCount,desc` kabul edilmiş üye sayısına göre azalan sıralama sağlar; eşit sayıda club'lar ID'ye göre artan sıralanır. `memberCount,asc` ve birden fazla sıralama alanıyla birlikte kullanımı `400 INVALID_PARAMETER` döner. `/clubs/participated` için `memberCount` sıralaması desteklenmez. `/clubs/participated` yalnız `ACCEPTED` ve silinmemiş membership kayıtlarını, ayrıca silinmemiş club'ları döndürür; `INVITED`, `JOIN_REQUESTED`, `DECLINED`, `KICKED` ve `LEFT` kayıtları dahil edilmez. İsteğe bağlı `role` parametresi `CREATOR`, `MODERATOR` veya `MEMBER` değerlerinden birini alır; verilmezse tüm roller listelenir.

`GET /clubs/{clubId}/members/invite-search` endpoint'i creator veya accepted moderator yetkisi ister. `query` 2–50 karakter olmalı; aktif kullanıcılar arasında username, ad, soyad veya tam adda case-insensitive içerik eşleşmesi aranır. Sayfalama `page`, `size` ve `sort` kabul eder; varsayılan sayfa boyutu 20, üst sınır 50'dir. Club'ta membership kaydı olmayan kullanıcılar ve `LEFT` durumundaki eski üyeler aday olabilir. `JOIN_REQUESTED`, `INVITED`, `ACCEPTED`, `DECLINED` veya `KICKED` dahil `LEFT` dışındaki her membership durumu sonuçlardan çıkarılır. Aday ile aramayı yapan kişi veya Club creator'ı arasında iki yönden herhangi bir aktif block ilişkisi varsa aday sonuçlardan çıkarılır. Yanıt alanları genel `/users/search` sözleşmesiyle aynıdır.

`/clubs/{clubId}/members` endpoint'i `status` (`INVITED`, `JOIN_REQUESTED`, `ACCEPTED`, `DECLINED`, `KICKED`, `LEFT`) ve `role` (`CREATOR`, `MODERATOR`, `MEMBER`) query parametrelerini bağımsız ve opsiyonel olarak kabul eder. `role` tekrarlanarak birden fazla rol birlikte filtrelenebilir; örneğin `GET /clubs/{clubId}/members?role=CREATOR&role=MODERATOR`. Birden fazla rol eşleşmesi OR mantığıyla değerlendirilir. Bu çoklu filtre `/clubs/participated` endpoint'ine uygulanmaz; oradaki `role` tek değerdir. Invite request yalnızca `userId` taşır; yeni veya yeniden davet edilen üyelikler `MEMBER` rolüyle açılır. Creator yalnız club oluşturulurken `CREATOR` olur; moderator rolü ayrı moderator atama endpoint'iyle verilir. Lifecycle `PRIVATE join → JOIN_REQUESTED → approve` ve `invite → INVITED → accept/decline` şeklindedir; `accept` ve `decline` yalnız authenticated kullanıcının kendi davetinde kullanılabilir.

`GET /clubs/{clubId}/members/me` yanıtı yalnız `role` ve `status` alanlarını taşır. Üyelik kaydı bulunmadığında boş `204 No Content` döner; `INVITED`, `JOIN_REQUESTED`, `DECLINED`, `KICKED` ve `LEFT` kayıtları varsa kayıtlı durumlarıyla döner. Club bulunamadığında veya silinmiş olduğunda mevcut `CLUB_NOT_FOUND` hata yanıtı (`404`, business error code `330`) döner.

Membership response'ları `membershipId`, `clubId`, `userId`, `userName`, `firstName`, `lastName` ve `profilePictureId` alanlarını taşır. Kullanıcı ve profil ilişkileri `LAZY` yüklenir; liste sorgusu silinmiş kullanıcıları dışlar.

`user-service` içindeki `ClubMembership.club` ve `ClubMembership.user` ilişkileri `LAZY`'dir. Bu servisteki iki FK de `ON DELETE CASCADE` kullanır. Kullanıcı hesabı fiziksel olarak silinse bile `Club` kaydı silinmez; ilgili membership satırları cascade ile silinir ve club açık kalır. Club creator kimliği cross-service olmayan plain bir alandır.

## Debate entegrasyonu

Debate oluşturma ayarlarında nullable `clubId` bulunur. Creator'ın ilgili club'ta `ACCEPTED` üyeliği olması gerekir. `DebateVisibility.CLUB` kullanılıyorsa debate'in club referansı bulunmalıdır. Club ile debate arasındaki `clubId` ilişkilendirildikten sonra PUT/PATCH ile eklenemez, kaldırılamaz veya başka bir club'a taşınamaz.

Club-scope debate katılımı:

| Kullanıcı durumu | Debate join sonucu |
|------------------|--------------------|
| Accepted club member | `ACCEPTED` participant |
| Accepted olmayan kullanıcı | `JOIN_REQUESTED` participant |
| Club'tan kicked kullanıcı | Doğrudan accepted olmaz; request/invite akışı kullanılabilir |

Club membership request'i ile debate participant request'i farklı lifecycle'lardır. Debate join request'ini yalnız debate creator'ı veya debate moderator'ı yönetir; club moderator'ı bu kararı veremez.

Club bilgisi okuma erişimini kısıtlamaz. Kick, accepted club üyeliğini düşürür ve doğrudan katılımı engeller. `GET /debates/{debateId}` CLUB detayında accepted club member veya accepted debate participant şartı vardır; sosyal block kuralları ayrıca uygulanır.

`GET /debates` herkese açık genel listeleme akışıdır; isteğe bağlı `clubId` query parametresiyle belirli bir club'a bağlı debate'ler filtrelenebilir. Parametre üyelik şartı getirmez. `GET /debates/live` genel liste olarak kalır ve `clubId` filtresi uygulamaz.

## Read model ve cache sözleşmesi

Debate-service PostgreSQL write modelinde `Club` ve `ClubMembership` local projection olarak bulunur. MongoDB ve Redis'e yalnızca gerekli club özeti taşınır:

| Read model | Club alanları |
|------------|---------------|
| `DebateSessionDocument.club` / `ClubEmbed` | `clubId`, `title`, `bannerRef` |
| `LiveDebateDocument` | `clubId`, `clubTitle`, `clubBannerRef` |

Debate create/update/detail/list response'larındaki `club` alanı da bu minimal snapshot sözleşmesini kullanır: `clubId`, `title`, `bannerRef`. Açıklama, kurallar ve visibility gibi tam Club profili alanları debate response'unda bulunmaz; bu bilgiler gerektiğinde user-service `GET /clubs/{clubId}` ile alınmalıdır.

Live debate listesi Redis cache üzerinden okunur. Cache içindeki club alanları yalnızca id, title ve banner bilgisidir; description, rules, visibility veya deleted alanları cache'e yazılmaz. MongoDB session document'ı da aynı minimal `ClubEmbed` snapshot'ını kullanır.

`ClubUpdatedEvent`, mevcut `debate-club-sync` consumer group'unda local PostgreSQL projection'ını günceller ve club'a bağlı debate snapshot'larını yeniler: MongoDB `DebateSessionDocument.club` alanlarında ve Redis LIVE kayıtlarında yalnız `title` ile `bannerRef` değiştirilir. Club description, rules, visibility veya deleted alanları debate read model'lerine taşınmaz. Mevcut consumer group kullanıldığı için bu senkronizasyon yeni bir group offset'i veya geçmiş event replay'i başlatmaz; daha önce işlenmiş event'lerden kalmış snapshot'lar için tek seferlik backfill gerekir. Debate create/update event'leri oluşturulma veya güncellenme anındaki id/title/banner değerlerini taşımaya devam eder.

## Event akışları

| Aggregate/Event kaynağı | Topic | Tüketim |
|-------------------------|-------|---------|
| user-service `aggregateType=club` | `club.events` | debate PostgreSQL projection, MongoDB snapshot ve Redis LIVE snapshot sync; file access sync; notification sync |
| file-service `aggregateType=club-banner` | `club-banner.events` | user-service banner ref sync |
| debate lifecycle event'leri | `debate.events` | Mongo, Redis, WebSocket ve notification consumer'ları |

Club lifecycle event'leri club ve membership projection'larını senkronize eder. Debate lifecycle event'lerindeki recipient listesi, accepted debate participant'ları ile accepted club member'ların duplicate kaldırılmış birleşimidir. Teknik event kimliği payload'a eklenmez; Debezium `__EventId__` header'ı notification idempotency için kullanılır.

Topic, aggregate type routing ve consumer group matrisi için [`debezium/DEBEZIUM.md`](../operations/debezium/DEBEZIUM.md) esas alınmalıdır.

## Club banner

Banner akışı profile picture akışına paraleldir:

| Method | Endpoint | Açıklama |
|--------|----------|----------|
| POST | `/files/clubs/{clubId}/banner` | Club creator veya accepted moderator için presigned upload URL oluşturur |
| POST | `/files/clubs/{clubId}/banner/{fileId}/confirm` | Banner nesnesini doğrular ve `bannerUrl` döner |
| DELETE | `/files/clubs/{clubId}/banner` | Banner'ı siler ve `bannerRef` alanını temizler |

```text
presigned upload URL
    -> client doğrudan S3'e yükler
    -> confirm sırasında S3 HEAD doğrulaması
    -> ClubBannerMetadata COMPLETED + outbox
    -> club-banner.events
    -> user-service Club.bannerRef güncellemesi
```

Banner metadata'sı file-service'teki `club_banner_metadata` tablosunda tutulur. `clubId` için cross-service FK yoktur. Yeni banner kayıtlarının object key'i `clubs/{clubId}/banner` şeklindedir; legacy UUID key'leri korunur. Banner değiştirildiğinde aynı metadata satırı ve object key kullanılır.

Confirm response içindeki `bannerUrl`, public CDN URL'idir ve `?v={updatedAt}` query parametresini taşır. `Cache-Control: public, max-age=31536000, immutable` değeri upload response'undaki `cacheControl` alanından alınarak doğrudan S3 PUT isteğinde gönderilmelidir. Client her istekte yeni timestamp üretmemelidir; yeni `v` yalnız confirm sonrası oluşan güncel URL ile gelir.

Silme endpoint'i `204 No Content` döner, metadata'yı soft-delete eder ve `ClubBannerDeletedEvent` ile user-service'teki `Club.bannerRef` alanının `null` yapılmasını sağlar. Profile picture endpoint'leri, cache header'ı ve event payload'ları için [`09-file-upload.md`](09-file-upload.md) esas alınmalıdır.

Detay: [`09-file-upload.md`](09-file-upload.md)

## İlgili hata kodları

- user-service: `330–333` (`CLUB_NOT_FOUND`, `CLUB_ACCESS_FORBIDDEN`, `MEMBERSHIP_NOT_FOUND`, `MEMBERSHIP_CONFLICT`)
- debate-service: `420–423` (`CLUB_NOT_FOUND`, `CLUB_ACCESS_FORBIDDEN`, `CLUB_SCOPE_INVALID`, `CLUB_ID_IMMUTABLE`)
- file-service: `500–504` dosya hataları; Club banner yetkisi için `510 CLUB_ACCESS_FORBIDDEN`

Tam tablo: [`01-error-codes.md`](01-error-codes.md)
