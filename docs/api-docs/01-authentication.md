# Auth Akışı

Register → Activate → Login → Token → Refresh → Logout
                     ↘ Deactivate → Login ile reactivate
                     ↘ Permanent delete
Native OAuth → Sign-in → App token pair
                         ↘ Yeni provider identity → Onboarding → App token pair

1. POST /auth/register     → 202 (aktivasyon kodu email, 10dk)
2. GET  /auth/activate-account → 200 (hesap aktif)
3. POST /auth/authenticate → 200 { token, refreshToken, roles }
4. Authorization: Bearer <token>
5. POST /auth/refresh      → 200 (rotation)
6. POST /auth/logout       → 204

Token: Access JWT 15dk, Refresh UUID 7gün. Deactivation sırasında refresh token'lar revoke edilir; access token blacklist tutulmadığı için mevcut access token doğal süresi dolana kadar geçerlidir.
Diğer: GET /auth/check-username, POST /auth/resend-activation, POST /auth/forgot-password, POST /auth/reset-password

Kayıt ve OAuth onboarding istekleri `legalAcceptance.documents` içinde güncel Terms of Service ve Community Guidelines sürümlerini taşır. İstemci önce public `GET /auth/legal-documents/current` çağrısıyla link, sürüm, locale ve yürürlük tarihini almalı; kabul kutuları işaretlendikten sonra aynı değerleri kayıt isteğine eklemelidir. Ayrıntı: [14-legal-acceptance.md](14-legal-acceptance.md).

## Mobil OAuth

Android'de Google; iOS'ta Google ve Apple girişi desteklenir. Web OAuth bu sürümde kapsam dışıdır. Mobil istemci provider identity token'ını ve her giriş için yeni üretilmiş raw nonce değerini `POST /auth/oauth/sign-in` endpoint'ine gönderir. Tanınan provider identity için mevcut uygulama access/refresh token çifti döner. Kimlik daha önce bağlanmamışsa `ACCOUNT_PENDING_ONBOARDING` (`businessErrorCode: 308`) döner; istemci aynı geçerli provider kanıtıyla `POST /auth/oauth/onboarding` çağırıp profil alanlarını tamamlar.

Provider e-postasının mevcut kullanıcı e-postasıyla eşleşmesi hesapları bağlamaz. Token doğrulama, onboarding alanları ve istemcide hata ele alma ayrıntıları için [02-oauth-mobile-client-integration.md](02-oauth-mobile-client-integration.md) belgesine bakın.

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

## Hesap Durumu ve Silme Akışları

`users.account_status` hesabın lifecycle kaynağıdır. Kullanılabilen değerler:

| Durum | Davranış |
|---|---|
| `PENDING_ACTIVATION` | Email aktivasyonu tamamlanmadan login yapılamaz; yalnızca aktivasyon akışı ve aktivasyon kodu yenileme kullanılabilir. |
| `ACTIVE` | Hesap normal şekilde kullanılabilir; arama ve public kullanıcı sonuçlarında görünür. |
| `DEACTIVATED` | Hesap dondurulmuştur; arama, public profil, sosyal ve yeni içerik akışlarında görünmez. Profil ve kullanıcıya ait dosya korunur. |

`POST /user/me/deactivate` parola istemez ve `204 No Content` döner. İşlem refresh token'ları revoke eder, downstream servislere `UserDeactivatedEvent` gönderir ve içerik kayıtlarını silmeden görünen kullanıcı alanlarını anonimleştirir. Profile picture dosyası file-service'te tutulur; Redis kullanıcı cache'i anonimleştirilmez, doğrudan invalidate edilir.

Dondurulmuş hesap, mevcut email ve doğru parola ile `POST /auth/authenticate` çağrısında tekrar `ACTIVE` olur ve token çifti döner. Bu akış için email aktivasyon kodu gerekmez. Reaktivasyon mevcut profil ve dosya referanslarını korur; `UserReactivatedEvent` ile debate-service'teki anonim kullanıcı alanları geri yüklenir. Anonimleştirilmiş içerikler yalnızca bu event ile geri yüklenir; sonraki `UserUpdatedEvent` anonim içeriklere eski kullanıcı bilgilerini tekrar yazmaz.

`DELETE /user/me`, parola kullanan hesaplarda mevcut parolayı; OAuth hesaplarında provider ile yeniden doğrulama kanıtını ister. OAuth kanıtı yeni identity token, yeni nonce ve tek kullanımlık authorization code içermelidir. Doğrulama başarılıysa kullanıcı kaydı user-service PostgreSQL'inden fiziksel olarak silinir ve `204 No Content` döner; provider token revoke işlemi retry kuyruğuna alınır. Bu işlem geri alınamaz; silinen kullanıcı tekrar login olamaz veya reaktive edilemez. User-service child kayıtları cascade ile temizlenir. Diğer servislerde içerik bütünlüğü korunur: debate içerikleri silinmez, plain `userId` retained content üzerinde korunur ancak görünen profil/yazar alanları anonim kalır; profil projection'ı ve Redis cache'i silinir/invalidate edilir, file-service profil resmi metadata'sını ve S3 nesnesini temizler fakat club banner içeriğini korur, notification-service kullanıcıya ait inbox kayıtlarını temizler. OAuth silme payload'ı için [02-oauth-mobile-client-integration.md](02-oauth-mobile-client-integration.md) belgesine bakın.

Deactivated veya fiziksel olarak silinmiş kullanıcılar hiçbir kullanıcı arama/public profil sonucunda görünmemelidir. Downstream consumer'lar ilgili event'leri idempotent işlemeli; gecikmiş `UserUpdatedEvent` silinmiş veya anonimleştirilmiş bir kullanıcı için yeni PII projection'ı oluşturmamalıdır.

Club ve membership endpoint'leri için `12-clubs.md` esas alınmalıdır. Club listesi ve profili membership gerektirmez; private görünürlük yalnız join sonucunu etkiler.

## Profil Güncelleme

`PUT /user/me/profile` ile güncellenebilen alanlar: **bio, education, location**.

`profilePictureId` artık bu endpoint'te **YOK** — profil resmi sadece file-service event bridge üzerinden otomatik set edilir (Detay: 06-file-upload.md). `ProfileResponse.profilePictureId` read-only'dir ve değeri public CDN URL'sidir (eski metadata ID değil).

Public profile response'unda `followers` ve `following` alanları sayfalıdır; `page` ve `size` parametreleriyle kontrol edilir. Restricted profile response'unda bu iki alan serialize edilmez.

## Token Refresh Rotation
Refresh token kullanıldığında rotate edilir: eski refresh token revoke edilir, yeni token çifti (access + refresh) verilir. Access token blacklist yok — doğal expire olur (15dk).

## WS Token Kullanımı
Login'den alınan JWT access token, WebSocket bağlantısı için de kullanılır. Detay: 09-websocket.md

## Error Code'lar
Endpoint başına dönebilecek error code numaraları (sadece numara, açıklama 08-error-codes.md'de):

| Endpoint | Error Codes |
|----------|-------------|
| POST /auth/register | 311 (USER_ALREADY_EXISTS), 360 (AGE_REQUIREMENT_NOT_MET), 361 (LEGAL_DOCUMENTS_UNAVAILABLE), 362 (LEGAL_DOCUMENT_VERSION_MISMATCH), 363 (LEGAL_ACCEPTANCE_REQUIRED) |
| GET /auth/activate-account | 301 (VERIFICATION_TOKEN_INVALID), 302 (ACCOUNT_ALREADY_ACTIVATED) |
| POST /auth/authenticate | 300 (BAD_CREDENTIALS), 306 (ACCOUNT_DISABLED), 307 (ACCOUNT_LOCKED), 360 (AGE_REQUIREMENT_NOT_MET) |
| POST /auth/oauth/sign-in | 308 (ACCOUNT_PENDING_ONBOARDING), 312–315 (OAuth identity/token errors), 318–319 (provider configuration/keys), 357 (provider unavailable) |
| POST /auth/oauth/onboarding | 311 (USER_ALREADY_EXISTS), 312 (AUTH_METHOD_CONFLICT), 313–315 (provider email/token errors), 318–319, 357 (provider errors), 360–362 (age/legal errors), 363 (LEGAL_ACCEPTANCE_REQUIRED) |
| POST /auth/refresh | 305 (REFRESH_TOKEN_INVALID), 306 (ACCOUNT_DISABLED), 307 (ACCOUNT_LOCKED), 360 (AGE_REQUIREMENT_NOT_MET) |
| POST /auth/resend-activation | 310 (USER_NOT_FOUND), 302 (ACCOUNT_ALREADY_ACTIVATED) |
| PUT /user/me | 310 (USER_NOT_FOUND), 360 (AGE_REQUIREMENT_NOT_MET) |
| PATCH /user/me | 310 (USER_NOT_FOUND), 360 (AGE_REQUIREMENT_NOT_MET) |
| GET /auth/legal-documents/current | 361 (LEGAL_DOCUMENTS_UNAVAILABLE) |
| GET /user/me/legal-acceptances | 310 (USER_NOT_FOUND), 361 (LEGAL_DOCUMENTS_UNAVAILABLE) |
| POST /user/me/legal-acceptances | 310 (USER_NOT_FOUND), 361–363 (legal acceptance errors) |
| POST /user/me/deactivate | 310 (USER_NOT_FOUND) |
| DELETE /user/me | 310 (USER_NOT_FOUND), 304 (INCORRECT_PASSWORD), 355–357 (OAuth deletion proof/provider errors) |
| PUT /user/me/profile | 310 (USER_NOT_FOUND) |
| POST /user/me/change-email | 310 (USER_NOT_FOUND), 304 (INCORRECT_PASSWORD) |
| POST /user/me/confirm-email | 301 (VERIFICATION_TOKEN_INVALID), 310 (USER_NOT_FOUND) |
| POST /user/me/change-password | 310 (USER_NOT_FOUND), 304 (INCORRECT_PASSWORD) |
| POST /user/me/confirm-password | 301 (VERIFICATION_TOKEN_INVALID), 304 (INCORRECT_PASSWORD) |
