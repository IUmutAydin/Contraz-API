# Account Deactivation and Erasure

## Amaç

Kullanıcı hesabı için geri alınabilir dondurma ile geri alınamaz kalıcı silme akışlarını birbirinden ayırmak. Kullanıcı arama sonuçlarında ve yeni etkileşimlerde görünmezken topluluk içeriklerinin bütünlüğünü korumak; kalıcı silmede doğrudan kişisel verileri ve kullanıcıya ait servis kayıtlarını temizlerken retained content kayıtlarının orijinal plain userId'sini koruyup görünen kullanıcı alanlarını anonimleştirmek.

## Hesap durumları

Kullanıcı hesabının durum kaynağı olarak `account_status` PostgreSQL enum'u kullanılır:

- `PENDING_ACTIVATION`: Kayıt tamamlandı, email aktivasyonu bekleniyor.
- `ACTIVE`: Hesap normal şekilde kullanılabilir.
- `DEACTIVATED`: Hesap donduruldu. Profil ve kullanıcıya ait dosya verisi user-service/file-service tarafında korunur; giriş sırasında doğru parola ile tekrar `ACTIVE` durumuna alınabilir.

Migration mevcut `users.deleted` değerinden ilk durumu türetip bu legacy kolonu `FALSE` olarak normalize eder. Ortak `BaseEntity` sözleşmesi nedeniyle kolon fiziksel olarak korunur; kullanıcı hesabı lifecycle'ında artık karar kaynağı değildir.

Kalıcı silmede user-service kullanıcısı fiziksel olarak silinir; bu işlem için ayrı bir enum durumu tutulmaz.

API ayrımı:

- `POST /user/me/deactivate`: hesabı geri alınabilir şekilde dondurur; parola gövdesi istemez.
- `DELETE /user/me`: parola doğrulamasıyla kalıcı silmeyi başlatır.

Kalıcı silme endpoint'inde `permanent` query parametresi kullanılmaz.

## Reaktivasyon sözleşmesi

Geçerli parola ile `/auth/authenticate` çağrısı dondurulmuş hesap için yeterlidir. Başarılı authentication sonrasında hesap `ACTIVE` yapılır ve `UserReactivatedEvent` yayınlanır. Email aktivasyon kodu yalnızca `PENDING_ACTIVATION` hesaplar için kullanılmaya devam eder.

`UserUpdatedEvent` yalnızca aktif kullanıcı profil güncellemeleri için embed alanlarını günceller. Anonimleştirilmiş debate embed'lerini geri yükleme yetkisi yalnızca açıkça tanımlanmış `UserReactivatedEvent` akışındadır. Böylece gecikmiş veya duplicate `UserUpdatedEvent` anonimliği bozmaz.

## Dondurma akışı

1. user-service `account_status=DEACTIVATED` yapar ve refresh token'ları revoke eder.
2. `UserDeactivatedEvent` outbox'a aynı transaction içinde yazılır.
3. debate-service MongoDB kullanıcı profilini anonim duruma alır ve mesaj, argüman, reaction, debate creator ve participant snapshot'larını `[Anonymous User]` olarak gösterir; içerik metinleri ve debate kayıtları silinmez.
4. Redis kullanıcı profil cache'i invalidate edilir.
5. file-service profil dosyalarını silmez; mevcut dosya ve metadata korunur.
6. user-service arama, sosyal grafik, profil ve yeni içerik/club işlemlerinde yalnızca `ACTIVE` kullanıcıları kabul eder.

Reaktivasyonda user-service mevcut profil ve dosya referanslarını koruduğu için kullanıcı yeniden profil fotoğrafı yüklemek zorunda kalmaz. Debate-service `UserReactivatedEvent` içindeki zenginleştirilmiş profil alanlarıyla kullanıcı profilini ve geçmiş embed'leri geri yükler.

## Kalıcı silme akışı

1. Kullanıcı parola ile yeniden doğrulanır.
2. User-service kendi child kayıtlarını PostgreSQL cascade'leriyle siler; club creator ve moderation audit kayıtları topluluk/audit bütünlüğü için plain userId ile kalır.
3. `UserDeletedEvent(userId)` outbox'a user kaydı silinmeden önce/aynı transaction içinde yazılır.
4. debate-service PostgreSQL user referanslarını değiştirmez; MongoDB embed'lerde görünen kullanıcı alanlarını anonimleştirir, plain userId'yi korur, kullanıcı profil projection'ını fiziksel olarak siler ve Redis profil cache'ini invalidate eder. Güncelleme event'leri yalnız mevcut profile update edilir; silinmiş profile geç gelen event yeni PII projection'ı oluşturamaz.
5. file-service mevcut profil resmi cleanup methoduyla profil metadata lifecycle kaydını ve S3 nesnelerini temizler; club banner metadata/S3 içeriği ile uploader plain userId'si korunur, kullanıcıya ait membership access kayıtları fiziksel olarak silinir.
6. notification-service silinen kullanıcının recipient veya actor olduğu inbox kayıtlarını fiziksel olarak temizler.

Kullanıcı ID'lerinin PostgreSQL sequence tarafından yeniden kullanılmaması ve downstream servislerde cross-service FK bulunmaması nedeniyle retained content içindeki plain userId yeni bir hesaba bağlanmaz. Görünen ad, kullanıcı adı, email ve profil resmi tutulmaz; event tekrar tesliminde anonimleştirme ve fiziksel silme işlemleri idempotent kalır.

## Event sözleşmesi

- `UserDeactivatedEvent(userId)`
- `UserReactivatedEvent(userId, email, firstName, lastName, userName, enabled, bio, education, profilePictureId, location)`
- `UserDeletedEvent(userId)`

Eski soft-delete event ve mapping sözleşmeleri kullanılmaz. Debezium `spring.json.type.mapping` kayıtları producer ve her consumer için yeni event sınıflarına göre güncellenir.

## Store ve privacy sınırı

Uygulama içi dondurma, kalıcı silmenin yerine geçmez. Apple ve Google mağaza akışları için uygulama içinden kalıcı silme başlatılmalı; Google Play için çalışan bir web silme URL'si de sağlanmalıdır. Kullanıcıyla ilişkilendirilebilen email, profil dosyası ve notification payload'ları kalıcı silmede tutulmamalıdır. Topluluk içeriği plain userId korunarak, görünen yazar bilgileri anonim şekilde tutulmalı ve retention gerekçesi Privacy Policy ile Data Safety beyanlarında açıklanmalıdır.

## Test kapsamı

- account status migration ve repository aktif kullanıcı filtreleri
- dondurma, login ile reaktivasyon ve refresh token revoke
- `UserUpdatedEvent` sonrası anonim embed'lerin değişmemesi
- `UserReactivatedEvent` sonrası profile, embed ve profile picture restore
- duplicate deactivation/reactivation/delete event'leri
- debate PostgreSQL content row bütünlüğü ve plain userId korunumu
- file-service S3/metadata cleanup ve club banner uploader anonimleştirmesi
- notification recipient/actor cleanup
- event type mapping ve DLT/retry davranışı
