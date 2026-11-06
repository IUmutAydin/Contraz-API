# Auth ve Hesap Akışları

Base path: `/api/v1`. Bu endpoint'ler Gateway üzerinden çağrılır.

```text
Parola kaydı → email aktivasyonu → parola ile giriş → access/refresh token
                                  ├─ refresh → yeni token çifti
                                  ├─ logout → refresh token revoke
                                  ├─ deactivate → geri alınabilir dondurma
                                  └─ delete → kalıcı hesap silme
```

Access JWT 15 dakika, refresh token 7 gündür. Refresh isteği token çiftini rotate eder. Deactivation sırasında refresh token'lar revoke edilir; access token blacklist tutulmadığı için mevcut access JWT doğal süresi dolana kadar geçerli kalabilir.

## Parola ile kayıt: client adımları

Bu akışta kullanıcının henüz hesabı veya oturumu yoktur. `GET /auth/legal-documents/current` public çağrısıyla belge metaverisini alın. Şu an sözleşmeler yayımlanana kadar kayıt için legal kabul zorunlu değildir; endpoint boş liste dönerse `legalAcceptance` göndermeden devam edin. Gelecekte zorunluluk açılırsa kullanıcı iki belgeyi açıkça kabul edip güncel metadata'yı kayıt isteğine eklemelidir. Ayrıntı için [04-legal-acceptance.md](04-legal-acceptance.md) dosyasını izleyin.

`POST /auth/register` JSON body örneği:

```json
{
  "firstName": "Ada",
  "lastName": "Yılmaz",
  "userName": "ada_yilmaz",
  "birthDate": "2000-05-20",
  "email": "ada@example.com",
  "password": "Str0ng!Pass",
  "legalAcceptance": {
    "documents": [
      {
        "documentKey": "TERMS_OF_SERVICE",
        "version": "<GET yanıtındaki sürüm>",
        "locale": "<GET yanıtındaki locale>"
      },
      {
        "documentKey": "COMMUNITY_GUIDELINES",
        "version": "<GET yanıtındaki sürüm>",
        "locale": "<GET yanıtındaki locale>"
      }
    ]
  }
}
```

`version` ve `locale` değerlerini hardcode etmeyin; son `GET /auth/legal-documents/current` yanıtından kopyalayın. İstek `202 Accepted` ve boş body döner. Bu, email aktivasyonunun gönderilmek üzere kabul edildiğini belirtir; client henüz token almaz. Aktivasyon bağlantısı `GET /auth/activate-account?token=<token>&email=<email>` çağırır ve `200 OK` döner. Ardından kullanıcı `POST /auth/authenticate` ile giriş yapar ve `token`, `refreshToken`, `roles` alır.

Client doğrulama kuralları: `firstName` ve `lastName` 2–50 karakter; `userName` 3–30 ASCII harf/rakam/`_`; `email` en fazla 254 karakter; `birthDate` geçmiş tarih ve hesap için 18+; password 8–16 karakter ve en az bir büyük harf, küçük harf, rakam ve özel karakter içermelidir. API request'inde `confirmPassword` alanı yoktur; varsa parola eşleşmesini formda client doğrular. Backend hata kodları için [01-error-codes.md](01-error-codes.md) dosyasına bakın.

`GET /auth/check-username?username=...` formda erken uygunluk kontrolü içindir; kayıt isteğinin sonucu source of truth'tur. İki istek arasında ad başkası tarafından alınabilir.

Diğer public auth işlemleri: `POST /auth/resend-activation`, `POST /auth/forgot-password`, `POST /auth/reset-password`.

Parola sıfırlama token'ı `POST /auth/reset-password` isteğinde tam 6 rakam olmalıdır. Email değiştirme akışında `POST /user/me/confirm-email` ve parola değiştirme akışında `POST /user/me/confirm-password` için de token tam 6 rakamdır. Bu alanları UI'da altı rakamla sınırlayın; baştaki sıfırları korumak için sayı değil metin olarak gönderin. Hesap e-postası ve yeni e-posta alanları en fazla 254 karakterdir.

`POST /auth/forgot-password`, e-posta kayıtlı olmasa veya hesap parola ile giriş kullanmasa da aynı `202 Accepted` yanıtını verir. Client yanıtı kullanıcı var/yok göstergesi olarak kullanmamalıdır. `POST /auth/resend-activation` için bulunmayan e-posta `BAD_CREDENTIALS` (300) ile eşlenir; `USER_NOT_FOUND` (310) dönmez.

Kayıt ve OAuth onboarding'de `legalAcceptance.documents` isteğe bağlıdır. Geçerli belgeler varsa kullanıcı kabul ettiğinde güncel sürüm ve locale değerlerini gönderin; kullanıcı kabul etmediyse bu alanı atlayın. Belgeler yokken kayıt engellenmez ve kabul kaydı oluşturulmaz. Ayrıntı: [04-legal-acceptance.md](04-legal-acceptance.md).

`LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE` varsayılanı `false`'tur; gerçek belgeler yayımlandığında Config Server'da `true` yaparak zorunluluğu açın. Bu ayar açıkken kayıt ve OAuth onboarding eksik/eski kabulü reddeder. Mevcut kullanıcıların sign-in'i ve token refresh'i legal kabulden bağımsızdır.

## Mobil OAuth

Android'de Google; iOS'ta Google ve Apple girişi desteklenir. Web OAuth bu sürümde kapsam dışıdır. Mobil istemci provider identity token'ını ve her giriş için yeni üretilmiş raw nonce değerini `POST /auth/oauth/sign-in` endpoint'ine gönderir. Tanınan provider identity için mevcut uygulama access/refresh token çifti döner. Kimlik daha önce bağlanmamışsa `ACCOUNT_PENDING_ONBOARDING` (`businessErrorCode: 308`) döner; istemci aynı geçerli provider kanıtıyla `POST /auth/oauth/onboarding` çağırıp profil alanlarını tamamlar.

Provider e-postasının mevcut kullanıcı e-postasıyla eşleşmesi hesapları bağlamaz. Token doğrulama, onboarding alanları ve istemcide hata ele alma ayrıntıları için [03-oauth-mobile-client-integration.md](03-oauth-mobile-client-integration.md) belgesine bakın.

Authentication ve refresh response'ları `roles` alanında kullanıcının global rollerini döner. Client UI görünürlüğü için bu alanı kullanmalı; JWT decode etmek zorunda değildir. Access JWT içindeki `authorities` claim'i server yetkilendirmesi için tutulur. API yetkisi her zaman server tarafından kontrol edilir. Rol değişiminden sonra yeni rollerin access token'a yansıması için refresh veya yeniden login gerekir.

Detay: Swagger → Authentication
Kullanıcı/Profil: Swagger → User / Profile

## Kullanıcı ve Profil Endpoint'leri

| Endpoint | Amaç |
|----------|------|
| GET /user/me | Giriş yapan kullanıcının hesabı |
| PUT / PATCH /user/me | Hesap bilgilerini tam/kısmi güncelle |
| POST /user/me/deactivate | Hesabı geri alınabilir şekilde dondur |
| DELETE /user/me | Parola hesabını mevcut parola, OAuth hesabını provider ile yeniden doğrulayarak kalıcı sil |
| POST /user/me/change-email | Email değişikliği başlat |
| POST /user/me/confirm-email | Email değişikliğini doğrula |
| POST /user/me/change-password | Şifre değişikliği başlat |
| POST /user/me/confirm-password | Şifre değişikliğini doğrula |
| GET /user/me/profile | Kendi profilini getir |
| GET /auth/legal-documents/current | Public güncel Terms ve Community Guidelines metaverisi |
| GET /user/me/legal-acceptances | Güncel Terms ve Community Guidelines kabul durumunu getir |
| POST /user/me/legal-acceptances | Güncel iki belgeyi kabul et ve kabul zamanını kaydet |
| PUT /user/me/profile | Kendi profilini güncelle |
| GET /users/search | Kullanıcı ara |
| GET /users/{id}/profile | Aktif ve kilitli olmayan public kullanıcı profilini ve sayfalı takipçi/takip edilen listelerini getir |

`GET /user/me` yanıtındaki `loginMethods`, hesapta kullanılabilen giriş yöntemlerini gösterir. Değerler `PASSWORD`, `GOOGLE` veya `APPLE` olabilir; bir hesap birden fazla yöntemle girişe sahipse dizi birden fazla değer içerir.

## Hesap Durumu ve Silme Akışları

`users.account_status` hesabın lifecycle kaynağıdır. Kullanılabilen değerler:

| Durum | Davranış |
|---|---|
| `PENDING_ACTIVATION` | Email aktivasyonu tamamlanmadan login yapılamaz; yalnızca aktivasyon akışı ve aktivasyon kodu yenileme kullanılabilir. |
| `ACTIVE` | Hesap normal şekilde kullanılabilir; arama ve public kullanıcı sonuçlarında görünür. |
| `DEACTIVATED` | Hesap dondurulmuştur; arama, public profil, sosyal ve yeni içerik akışlarında görünmez. Profil ve kullanıcıya ait dosya korunur. |

`POST /user/me/deactivate` parola istemez ve `204 No Content` döner. İşlem refresh token'ları revoke eder, downstream servislere `UserDeactivatedEvent` gönderir ve içerik kayıtlarını silmeden görünen kullanıcı alanlarını anonimleştirir. Profile picture dosyası file-service'te tutulur; Redis kullanıcı cache'i anonimleştirilmez, doğrudan invalidate edilir.

Dondurulmuş hesap, mevcut email ve doğru parola ile `POST /auth/authenticate` çağrısında tekrar `ACTIVE` olur ve token çifti döner. Bu akış için email aktivasyon kodu gerekmez. Reaktivasyon mevcut profil ve dosya referanslarını korur; `UserReactivatedEvent` ile debate-service'teki anonim kullanıcı alanları geri yüklenir. Anonimleştirilmiş içerikler yalnızca bu event ile geri yüklenir; sonraki `UserUpdatedEvent` anonim içeriklere eski kullanıcı bilgilerini tekrar yazmaz.

`DELETE /user/me`, parola kullanan hesaplarda mevcut parolayı; OAuth hesaplarında provider ile yeniden doğrulama kanıtını ister. OAuth kanıtı yeni identity token, yeni nonce ve tek kullanımlık authorization code içermelidir. Doğrulama başarılıysa kullanıcı kaydı user-service PostgreSQL'inden fiziksel olarak silinir ve `204 No Content` döner; provider token revoke işlemi retry kuyruğuna alınır. Bu işlem geri alınamaz; silinen kullanıcı tekrar login olamaz veya reaktive edilemez. User-service child kayıtları cascade ile temizlenir. Diğer servislerde içerik bütünlüğü korunur: debate içerikleri silinmez, plain `userId` retained content üzerinde korunur ancak görünen profil/yazar alanları anonim kalır; profil projection'ı ve Redis cache'i silinir/invalidate edilir, file-service profil resmi metadata'sını ve S3 nesnesini temizler fakat club banner içeriğini korur, notification-service kullanıcıya ait inbox kayıtlarını temizler. OAuth silme payload'ı için [03-oauth-mobile-client-integration.md](03-oauth-mobile-client-integration.md) belgesine bakın.

Deactivated veya fiziksel olarak silinmiş kullanıcılar hiçbir kullanıcı arama/public profil sonucunda görünmemelidir. Downstream consumer'lar ilgili event'leri idempotent işlemeli; gecikmiş `UserUpdatedEvent` silinmiş veya anonimleştirilmiş bir kullanıcı için yeni PII projection'ı oluşturmamalıdır.

### Hesap lifecycle Kafka event sözleşmeleri

Bunlar client API'si değil inter-service event payload'larıdır; `user.events` topic'inden Debezium outbox flow'uyla yayınlanır ve debate/file/notification servislerinin consumer'ları içindir. Sözleşme alanları user-service event record'larından alınmıştır:

| Event | Trigger | Payload alanları |
|---|---|---|
| `UserDeactivatedEvent` | `POST /user/me/deactivate` | `userId` |
| `UserReactivatedEvent` | Dondurulmuş hesabın başarılı login ile `ACTIVE`'e dönmesi | `userId`, `email`, `firstName`, `lastName`, `userName`, `enabled`, `bio`, `education`, `profilePictureId`, `location` |
| `UserDeletedEvent` | `DELETE /user/me` (hard delete) | `userId` |

Store Review gereği Apple ve Google, uygulama içinde hesap silme imkânı ister; `DELETE /user/me` akışı bu zorunluluğu karşılar ve bir güncelleme bu imkânı kaldırmamalıdır. Ayrıca her iki mağaza, uygulama içinde görüntülenen privacy policy bağlantısında veri saklama/retention politikasının adresine yer verilmesini bekler; güncel saklama süreleri bu politikada açıkça tanımlanmalıdır.

Club ve membership endpoint'leri için `05-clubs.md` esas alınmalıdır. Club listesi ve profili membership gerektirmez; private görünürlük yalnız join sonucunu etkiler.

## Profil Güncelleme

`PUT /user/me/profile` ile güncellenebilen alanlar: **bio, education, location**.

Profil formundaki metin limitleri:

| Alan | Üst sınır | UI önerisi |
|------|-----------|------------|
| `bio` | 120 karakter | Sayaç gösterin; kısa profil özeti olarak düzenleyin. |
| `education` | 80 karakter | Sayaç gösterin; okul ve bölüm bilgisini kısa tutun. |
| `location` | 60 karakter | Sayaç gösterin; şehir/ülke biçiminde kısa değer alın. |

Bu alanlar istekte boş bırakılabilir veya `null` gönderilebilir. Client sayaçları backend limitleriyle aynı tutmalıdır.

`profilePictureId` artık bu endpoint'te **YOK** — profil resmi sadece file-service event bridge üzerinden otomatik set edilir (Detay: 09-file-upload.md). `ProfileResponse.profilePictureId` read-only'dir ve değeri public CDN URL'sidir (eski metadata ID değil).

Public profile response'unda `followers` ve `following` alanları sayfalıdır; `page` ve `size` parametreleriyle kontrol edilir. Restricted profile response'unda bu iki alan serialize edilmez.

## Token Refresh Rotation
Refresh token kullanıldığında rotate edilir: eski refresh token revoke edilir, yeni token çifti (access + refresh) verilir. Access token blacklist yok — doğal expire olur (15dk).

## WS Token Kullanımı
Login'den alınan JWT access token, WebSocket bağlantısı için de kullanılır. Detay: 10-websocket.md

## Error Code'lar
Tablodaki kodlar endpoint'e özgü domain hatalarıdır. Geçersiz body alanları için user-service `VALIDATION_ERROR` (390), geçersiz query/path parametresi için `INVALID_PARAMETER` (393), beklenmeyen sunucu hatası için `SERVER_ERROR` (392) de gelebilir. Auth korumalı endpoint'lerde token'ın hangi katmanda reddedildiğine göre Gateway `AUTHENTICATION_REQUIRED`/`INVALID_TOKEN` (700/701) veya user-service `AUTHENTICATION_REQUIRED`/`ACCESS_DENIED` (395/396) dönebilir. Alan açıklaması ve client hata stratejisi: [01-error-codes.md](01-error-codes.md).

| Endpoint | Error Codes |
|----------|-------------|
| GET /auth/check-username | 393 (INVALID_PARAMETER) |
| POST /auth/register | 311 (USER_ALREADY_EXISTS), 317 (USER_ROLE_NOT_CONFIGURED), 340 (EMAIL_SEND_FAILED), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED), 360 (AGE_REQUIREMENT_NOT_MET), 361 (LEGAL_DOCUMENTS_UNAVAILABLE), 362 (LEGAL_DOCUMENT_VERSION_MISMATCH), 363 (LEGAL_ACCEPTANCE_REQUIRED) |
| GET /auth/activate-account | 301 (VERIFICATION_TOKEN_INVALID), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED) |
| POST /auth/authenticate | 300 (BAD_CREDENTIALS), 306 (ACCOUNT_DISABLED), 307 (ACCOUNT_LOCKED), 309 (ACCOUNT_PENDING_ACTIVATION), 360 (AGE_REQUIREMENT_NOT_MET) |
| POST /auth/oauth/sign-in | 306 (ACCOUNT_DISABLED), 307 (ACCOUNT_LOCKED), 308 (ACCOUNT_PENDING_ONBOARDING), 309 (ACCOUNT_PENDING_ACTIVATION), 312–315 (OAuth identity/email/token errors), 318–319 (provider configuration/keys), 357 (provider unavailable), 360 (AGE_REQUIREMENT_NOT_MET) |
| POST /auth/oauth/onboarding | 306–307 (account state), 309 (ACCOUNT_PENDING_ACTIVATION), 311 (USER_ALREADY_EXISTS), 312 (AUTH_METHOD_CONFLICT), 313–315 (provider email/token errors), 317 (USER_ROLE_NOT_CONFIGURED), 318–319 and 357 (provider errors), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED), 360–363 (age/legal errors) |
| POST /auth/refresh | 305 (REFRESH_TOKEN_INVALID), 306 (ACCOUNT_DISABLED), 307 (ACCOUNT_LOCKED), 360 (AGE_REQUIREMENT_NOT_MET) |
| POST /auth/logout | 305 (REFRESH_TOKEN_INVALID) |
| POST /auth/resend-activation | 300 (BAD_CREDENTIALS; e-posta bulunamadı), 302 (ACCOUNT_ALREADY_ACTIVATED), 340 (EMAIL_SEND_FAILED) |
| POST /auth/forgot-password | 340 (EMAIL_SEND_FAILED); bilinmeyen e-posta veya OAuth-only hesap için hata dönmez |
| POST /auth/reset-password | 301 (VERIFICATION_TOKEN_INVALID), 316 (PASSWORD_AUTHENTICATION_REQUIRED) |
| GET /user/me | 310 (USER_NOT_FOUND) |
| PUT /user/me | 310 (USER_NOT_FOUND), 311 (USER_ALREADY_EXISTS), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED), 360 (AGE_REQUIREMENT_NOT_MET) |
| PATCH /user/me | 310 (USER_NOT_FOUND), 311 (USER_ALREADY_EXISTS), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED), 360 (AGE_REQUIREMENT_NOT_MET; yalnızca `birthDate` gönderilmişse) |
| GET /auth/legal-documents/current | 361 (LEGAL_DOCUMENTS_UNAVAILABLE) |
| GET /user/me/legal-acceptances | 310 (USER_NOT_FOUND), 361 (LEGAL_DOCUMENTS_UNAVAILABLE) |
| POST /user/me/legal-acceptances | 310 (USER_NOT_FOUND), 361–363 (legal acceptance errors) |
| POST /user/me/deactivate | 310 (USER_NOT_FOUND), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED) |
| DELETE /user/me | 310 (USER_NOT_FOUND), 304 (INCORRECT_PASSWORD), 316 (PASSWORD_AUTHENTICATION_REQUIRED), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED), 355–357 (OAuth deletion proof/provider errors) |
| PUT /user/me/profile | 310 (USER_NOT_FOUND) |
| POST /user/me/change-email | 304 (INCORRECT_PASSWORD), 310 (USER_NOT_FOUND), 311 (USER_ALREADY_EXISTS), 316 (PASSWORD_AUTHENTICATION_REQUIRED), 340 (EMAIL_SEND_FAILED) |
| POST /user/me/confirm-email | 301 (VERIFICATION_TOKEN_INVALID), 306 (ACCOUNT_DISABLED), 341 (OUTBOX_PAYLOAD_SERIALIZATION_FAILED) |
| POST /user/me/change-password | 303 (PASSWORD_MISMATCH), 304 (INCORRECT_PASSWORD), 310 (USER_NOT_FOUND), 316 (PASSWORD_AUTHENTICATION_REQUIRED), 340 (EMAIL_SEND_FAILED) |
| POST /user/me/confirm-password | 301 (VERIFICATION_TOKEN_INVALID), 306 (ACCOUNT_DISABLED) |

`PUT` ve `PATCH /user/me` içindeki e-posta/kullanıcı adı çakışması `311` döndürür; iki endpoint'in doğum tarihi davranışı farklıdır: `PUT` doğum tarihini zorunlu ve kontrol edilen alan olarak alır, `PATCH` yalnızca alan gönderilmişse kontrol eder. `POST /auth/activate-account` token'ı daha önce kullanılmış/yanlışsa `301` döndürür; `302` yalnızca yeniden aktivasyon isteği yapılırken hesap zaten aktifse kullanılır.

İstek DTO doğrulama hatası `390 (VALIDATION_ERROR)`, eksik/geçersiz query veya path parametresi `393 (INVALID_PARAMETER)`, okunamayan JSON `394 (INVALID_REQUEST)` ve beklenmeyen hata `392 (SERVER_ERROR)` ile dönebilir. Oturum gerektiren satırlarda auth katmanına göre Gateway `700/701` veya user-service `395/396` de gelebilir. Tüm servislerin tam sözleşmesi ve hata yanıtı örnekleri [01-error-codes.md](01-error-codes.md) içindedir.
