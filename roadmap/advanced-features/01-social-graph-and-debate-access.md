# Sosyal Graph ve Debate Erişim Roadmap'i

## Durum

- Karar aşaması tamamlandı
- Aşama 1 user-service üzerinde tamamlandı
- Aşama 2 debate-service MongoDB projection kısmı uygulandı
- Aşama 4 block ve debate erişim kuralları uygulandı; Aşama 5 KICKED participant düzeltmesi uygulanıyor
- Sosyal grafik şeması `V6__create_social_relations.sql` migration'ında oluşturuldu

## Uygulanan Kararlar ve Kapsam

- Follow ve block ilişkileri fiziksel olarak silinir; sosyal komutlar soft delete kullanmaz.
- Kullanıcının soft delete edilmesi sosyal ilişki kayıtlarını silmez. Hard delete durumunda PostgreSQL `ON DELETE CASCADE` ilişkileri temizler.
- Follow ve block komutları idempotenttir; bulunmayan unfollow/unblock işlemi hata üretmez.
- Block işlemi iki yöndeki follow ilişkisini fiziksel olarak kaldırır ve ilgili `USER_UNFOLLOWED` event'lerini üretir.
- `UserUnfollowedEvent` reason alanı taşımaz; ilişki yönü ve zaman bilgisi yeterlidir.
- Public profile response'u requester'a göre `self`, `following`, `followedBy`, `blocking` ve `blockedBy` alanlarını içerir.
- Self follow/block ve block ilişkisi bulunan kullanıcılar arasındaki follow/block komutları domain exception ve business error code ile reddedilir.

## Hedef

Tek yönlü takip ve kullanıcı engelleme özelliklerini `user-service` üzerinde yönetmek; ilgili değişiklikleri Kafka ile `debate-service` tarafına aktararak debate erişim kurallarını uygulamak.

## Kabul Edilen Ürün Kararları

- Takip ilişkisi tek yönlü olacak.
- Private profil MVP için zorunlu değil ve bu feature kapsamına alınmayacak.
- Kullanıcı başka bir kullanıcıyı takip edebilecek ve takipten çıkabilecek.
- Kullanıcı kendi takipçi listesinden bir takipçiyi çıkarabilecek.
- Public profil nedeniyle çıkarılan takipçi daha sonra yeniden takip edebilecek; bunun kesin olarak engellenmesi için block kullanılacak.
- Follow ve block ilişkilerinin source of truth'ı `user-service` PostgreSQL olacak.
- Follow ve block değişiklikleri transactional outbox üzerinden Kafka'ya aktarılacak.
- `debate-service`, follow ve block projection'larını MongoDB üzerinde tutacak.
- DM bu feature ve MVP kapsamından çıkarıldı.
- Block, geçmiş tüm içerikleri global olarak gizlemeyecek.
- Block, üçüncü bir kullanıcıya ait ortak debate içindeki mesaj ve sesi otomatik olarak filtrelemeyecek.
- Blocker oda sahibiyse, blocked kullanıcı blocker'ın public veya private odasına yeni katılım sağlayamayacak.
- Block işlemi sırasında odada bulunan kullanıcı otomatik çıkarılmayacak; oda sahibi mevcut kick yetkisini kullanabilecek.
- Block işlemi öncesinde participant kaydı oluşmuş fakat odanın dışında bulunan kullanıcı tekrar erişmeye çalıştığında engellenecek.
- Blocker tarafından oluşturulan archived debate, blocked kullanıcıya gösterilmeyebilecek.
- `KICKED` durumundaki participant aynı debate'e yeniden katılamayacak.

## Kapsam Dışı

- DM ve grup mesajlaşması
- Private profil ve follow-request kabul akışı
- Aktif odadaki blocked kullanıcıyı block işlemiyle otomatik kick etme
- Ortak üçüncü taraf debate'lerinde blocked içeriği, chat mesajını veya sesi kişisel olarak gizleme
- Eski debate kayıtlarını toplu biçimde yeniden işleme
- Notification service ve push notification
- Kulüp, matchmaking, badge, ranking ve turnuva özellikleri
- Admin paneli ve şikâyet/feedback akışı

## Servis Sınırları

### user-service

Sorumluluklar:

- Follow ve block ilişkilerinin source of truth kayıtlarını tutmak
- Follow, unfollow, follower removal, block ve unblock komutlarını yürütmek
- İlişki kurallarını ve idempotency'yi uygulamak
- Aynı PostgreSQL transaction'ında ilgili outbox kaydını oluşturmak
- Kullanıcıya ait follower, following ve block listelerini sunmak

### debate-service

Sorumluluklar:

- Social event'leri Kafka üzerinden tüketmek
- MongoDB follow ve block projection'larını idempotent biçimde güncellemek
- Block projection üzerinden debate read ve access kurallarını uygulamak
- Kicked participant'ın yeniden katılım açığını kapatmak

Servisler arasında senkron REST çağrısı yapılmayacak.

## Aşama 1 — user-service Social Graph

### Veri Modeli

- [x] Follow ilişkisi için JPA entity oluştur
- [x] Block ilişkisi için JPA entity oluştur
- [x] Follow ilişkisinde `followerUser` ve `followedUser` alanlarını tanımla
- [x] Block ilişkisinde `blockerUser` ve `blockedUser` alanlarını tanımla
- [x] Self-follow ve self-block işlemlerini engelle
- [x] Duplicate follow ve block kayıtlarını unique constraint ile engelle
- [x] Follower, following, blocker ve blocked sorgularına uygun PostgreSQL indekslerini ekle
- [x] Sosyal ilişki komutları için hard delete kararını netleştir
- [x] Gerekli Flyway migration dosyasını `V6__create_social_relations.sql` olarak ekle

### API Taslağı

- [x] Kullanıcı takip etme endpoint'i
- [x] Kullanıcı takipten çıkma endpoint'i
- [x] Takip edilenleri sayfalı listeleme endpoint'i
- [x] Takipçileri sayfalı listeleme endpoint'i
- [x] Takipçiyi kendi takipçi listesinden çıkarma endpoint'i
- [x] Kullanıcı engelleme endpoint'i
- [x] Kullanıcı engelini kaldırma endpoint'i
- [x] Engellenen kullanıcıları sayfalı listeleme endpoint'i
- [x] Follow ve block durumunu public profile response'a ekleme
- [x] İşlemleri idempotent hale getirme
- [x] Block sırasında iki yönlü mevcut follow ilişkilerini kaldırma

### Event Sözleşmeleri

- [x] `UserFollowedEvent`
- [x] `UserUnfollowedEvent`
- [x] `UserBlockedEvent`
- [x] `UserUnblockedEvent`

Event'lerde asgari olarak aşağıdaki alanlar bulunmalı:

- `sourceUserId`
- `targetUserId`
- `occurredAt`
- Gerekli event'lerde işlemi başlatan kullanıcı event yönüyle belirlenir
- Unfollow event'lerinde reason alanı kullanılmaz; block kaynaklı follow temizliği için her kaldırılan yön ayrı event olarak yayınlanır

Event consumer'larının enrichment amacıyla `user-service` veya MongoDB okumasına ihtiyaç duymaması sağlanmalı.

### Follower Removal Davranışı

- [x] `follower -> currentUser` ilişkisini kaldıran ayrı endpoint'i ekle
- [x] İlişki kaldırıldığında `UserUnfollowedEvent` yayınla
- [x] Karşı kullanıcıya otomatik notification üretme
- [x] Public profil nedeniyle yeniden follow işlemini serbest bırak
- [x] Kesin yeniden erişim engeli için block kullanımını koru

## Aşama 2 — debate-service MongoDB Projection

### Follow Projection

- [x] Follow ilişkisini edge başına document olarak modelle
- [x] Follower ve followed user ID alanlarını tut
- [x] Event ID veya eşdeğer idempotency bilgisini işle
- [x] `(followerUserId, followedUserId)` unique compound index ekle
- [x] Follower'a göre following ID listesi sorgusunu destekleyen index ekle
- [x] Follow ve unfollow event'lerini `MongoTemplate` ile işle

### Block Projection

- [x] Block ilişkisini edge başına document olarak modelle
- [x] Blocker ve blocked user ID alanlarını tut
- [x] Event ID veya eşdeğer idempotency bilgisini işle
- [x] `(blockerUserId, blockedUserId)` unique compound index ekle
- [x] Blocker ve blocked yönlerinde erişim kontrolünü destekleyen indeksleri ekle
- [x] Block ve unblock event'lerini `MongoTemplate` ile işle

### Eventual Consistency

- [x] `user-service` cevabından Kafka projection güncellemesine kadar oluşabilecek kısa gecikmeyi kabul et
- [x] Client'ın follow/block işlemi sonrasında yerel görünümü hemen güncellemesini planla
- [x] Consumer retry ve DLT davranışını mevcut Kafka standardıyla uygula
- [ ] Projection tutarsızlığı için reconciliation ihtiyacını uygulama aşamasında değerlendir

Projection kararında aktif olmayan tombstone document'ı yerine fiziksel delete kullanılır. Kaynak PostgreSQL'de silinen follow/block edge'i, ilgili unfollow/unblock event'i tüketildiğinde MongoDB projection'ından da silinir; tekrar gelen delete event'i no-op'tur.

## Aşama 4 — Block ve Debate Erişim Kuralları

### Yeni Katılım

Blocked kullanıcı aşağıdaki durumda blocker'ın oluşturduğu debate'e girememeli:

```text
debate.creatorUserId == block.blockerUserId
requestingUserId == block.blockedUserId
```

Bu kontrol public ve private debate için aynı uygulanmalı.

- [x] Join öncesinde block projection kontrolü
- [x] Join-request öncesinde block projection kontrolü
- [x] Invite oluşturulurken blocker creator'ın blocked kullanıcıyı davet etmesini engelleme
- [x] Moderatorün creator tarafından blocked kullanıcıyı davet etmesini engelleme
- [x] Pending invite kabulünde block kontrolü
- [x] WebSocket debate subscription aşamasında gerekli erişim kontrolü
- [x] LiveKit token üretiminde block kontrolü
- [x] Oda dışında bulunan mevcut accepted participant'ın yeniden bağlanmasında block kontrolü

### Aktif Odadaki Kullanıcı

- [ ] Block komutu sonrasında otomatik kick uygulama
- [ ] Mevcut oda sahibi kick akışını kullanmaya devam et
- [ ] Blocker oda sahibi değilse block nedeniyle başka kullanıcının oda katılımını değiştirme
- [ ] Üçüncü taraf debate içinde chat, argument ve sesi block nedeniyle filtreleme
- [ ] Oda moderator mute/kick yetkilerini koru

### Archived Debate

- [ ] Blocker tarafından oluşturulan archived debate detay erişimini blocked kullanıcı için reddet
- [ ] Blocker'a ait archived debate'leri blocked kullanıcıların arama ve liste sonuçlarından çıkar
- [ ] Üçüncü taraf archived debate içindeki blocker/blocked içeriklerini geriye dönük filtreleme
- [ ] Creator dışındaki bir participant'ın block ilişkisinin archive görünürlüğünü değiştirmemesini sağla

## Aşama 5 — KICKED Participant Düzeltmesi

Mevcut davranışta `KICKED` participant yeniden join isteği oluşturabiliyor. Kick bu debate için terminal durum olmalı.

- [x] `KICKED` status ile join denendiğinde domain exception fırlat
- [x] Yeni business error code tanımla
- [x] Domain exception'ı `@Order(1)` handler içinde uygun HTTP status ile eşleştir
- [x] Önerilen HTTP davranışını `403 Forbidden` olarak uygula
- [x] `resolveJoinStatus` üzerinden `KICKED -> JOIN_REQUESTED` geçişini kaldır
- [x] Invite akışının `KICKED` participant'ı tekrar `INVITED` yaparak kuralı aşmasını engelle
- [x] Accept veya başka participant endpoint'leri üzerinden bypass olmadığını doğrula
- [x] Creator/moderator için yalnızca KICKED participant üzerinde çalışan `unkickParticipant` işlemini ekle
- [ ] Public ve private debate için yeniden join integration testlerini tamamla
- [x] Moderator invite bypass unit testi ekle

## Güvenlik ve Tutarlılık Kuralları

- [ ] Controller doğrudan repository'ye erişmemeli
- [ ] Entity hiçbir response içinde expose edilmemeli
- [ ] DTO'lar record olmalı
- [ ] DTO, entity, event ve document dönüşümleri MapStruct ile yapılmalı
- [ ] Yeni dependency eklenmemeli
- [ ] Cross-service FK oluşturulmamalı
- [ ] Kafka event'leri transactional outbox üzerinden yayınlanmalı
- [ ] Debezium consumer MongoDB'den enrichment okumamalı
- [ ] MongoDB erişimleri `MongoTemplate` ve gerekli aggregation pipeline'lar ile yapılmalı
- [ ] Redis eklenirse yalnız cache olarak kullanılmalı
- [ ] Tüm log mesajları İngilizce olmalı

## Test Kapsamı

### user-service

- [x] Follow/unfollow unit testleri
- [x] Follower removal unit ve controller integration testleri
- [x] Block/unblock unit ve controller integration testleri
- [x] Self ve duplicate işlem testleri
- [x] Block sırasında follow cleanup testi
- [x] Outbox event payload testleri
- [x] Repository query ve pagination integration testleri

### debate-service

- [x] Follow projection Kafka consumer testleri
- [x] Block projection Kafka consumer testleri
- [x] Duplicate event idempotency testleri
- [ ] Public ve private debate block erişim testleri
- [ ] Archived debate görünürlük testleri
- [ ] Aktif üçüncü taraf debate'in block nedeniyle etkilenmediğini doğrulayan testler
- [ ] WebSocket subscription block testleri
- [ ] LiveKit token block testleri
- [ ] Kicked participant join ve invite bypass testleri

Tüm build ve test komutları yalnızca `scripts/dev.sh` üzerinden çalıştırılmalı.

## Önerilen Uygulama Sırası

1. `user-service` follower/following/block listeleme ve follower removal API'lerini tamamla
2. `debate-service` MongoDB follow/block document ve consumer'larını ekle
3. Kafka projection idempotency, retry/DLT ve event sözleşmesi testlerini ekle
4. Kicked participant yeniden katılım düzeltmesini uygula
5. Block tabanlı debate access guard'larını ekle
6. Archived debate görünürlük kurallarını uygula
7. Tüm cross-service integration testlerini tamamla

## Bir Sonraki Karar Noktası

`debate-service` projection'ları için şu sözleşmeler uygulanmıştır:

- Follow/block projection document'larında event idempotency ve izlenebilirlik için payload'daki event ID string olarak tutulur.
- Projection silme işlemi fiziksel delete kullanır.

Devam eden kararlar:
- Block erişim kontrolü önce join akışında mı, yoksa ortak bir access guard üzerinden mi uygulanacak?

## Tamamlanma Kriterleri

- [ ] Kullanıcı tek yönlü follow ve unfollow yapabiliyor
- [ ] Kullanıcı follower listesinden takipçi çıkarabiliyor
- [ ] Follow değişiklikleri Kafka üzerinden `debate-service` MongoDB projection'ına yansıyor
- [ ] Block değişiklikleri Kafka üzerinden `debate-service` MongoDB projection'ına yansıyor
- [ ] Blocked kullanıcı blocker'ın oluşturduğu public veya private debate'e yeni katılım sağlayamıyor
- [ ] Block sırasında aktif odada bulunan kullanıcı otomatik çıkarılmıyor
- [ ] Üçüncü taraf debate içeriği ve sesi block nedeniyle otomatik filtrelenmiyor
- [ ] Blocker'a ait archived debate blocked kullanıcıya gösterilmiyor
- [ ] `KICKED` participant join veya invite bypass ile aynı debate'e dönemiyor
- [ ] Servisler arasında senkron REST çağrısı bulunmuyor
- [ ] İlgili tüm hedefli testler `scripts/dev.sh` üzerinden geçiyor
