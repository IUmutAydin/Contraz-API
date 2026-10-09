# OAuth Authentication: Google ve Apple

## Durum

- Mimari kararlar kullanıcıyla görüşülerek netleştirildi.
- Sprint 1 baseline/entity, Sprint 2 JWT kimliği ve Sprint 3 ortak OAuth API/doğrulama sınırı uygulandı; Sprint 4 ve sonrası bu çalışmanın dışında.
- Bu plan katmanlı sprint/PR birimleriyle ilerlemek ve tek bir büyük diff oluşmasını önlemek için hazırlandı.
- Sprint süreleri ve takvim tarihleri sabitlenmedi; her sprintin bitiş ölçütü aşağıda tanımlandı.

## Amaç ve sınırlar

user-service mevcut e-posta/parola kayıt ve giriş akışını korurken Android'de Google, iOS'ta Google ve Apple ile giriş ekleyecek. Web uygulaması ve web OAuth akışı bu ürün kapsamına dahil değildir. Google'ın native ID token'ları için Google Web OAuth client ID'si yalnız `serverClientId`/backend audience olarak kullanılır; browser origin, callback veya web sign-in yapılandırılmaz. Kullanıcı kimliği e-posta değil, user-service içindeki kullanıcı ID'si ve sağlayıcıya ait sabit subject değeri olacak.

İlk sürüm hesap bağlama veya hesap birleştirme sağlamayacak. Google ve Apple istemcileri ile user-service arasında provider token doğrulama sözleşmesi bu dokümanın kapsamındadır. İstemci uygulamalarının gerçek ekran ve SDK kodları bu backend planının dışında kalır; ancak her platformun backend'e göndereceği kanıt ve alacağı hata sözleşmesi burada tanımlanır.

## Uygulama öncesi kod tabanında görülen durum

- [RegistrationRequest](../../user-service/src/main/java/com/founder/userservice/dto/request/authentication/RegistrationRequest.java) ad, soyad, kullanıcı adı, doğum tarihi, e-posta ve parola ister. E-posta aktivasyon token'ı oluşturulur; kayıt `PENDING_ACTIVATION` durumunda başlar.
- [AuthenticationService](../../user-service/src/main/java/com/founder/userservice/service/authentication/AuthenticationService.java) parolayla giriş yapar, JWT üretir, refresh token oluşturur ve dondurulmuş kullanıcıyı başarılı girişte `ACTIVE` durumuna alıp `USER_REACTIVATED` event'i yayınlar.
- [user-service JwtService](../../user-service/src/main/java/com/founder/userservice/security/JwtService.java) şu anda JWT `sub` alanına `UserDetails.getUsername()` değerini, yani e-postayı yazar. Ayrıca `userId`, `fullname` ve `authorities` claim'leri üretir.
- [api-gateway JwtAuthenticationFilter](../../api-gateway/src/main/java/com/founder/gateway/filter/JwtAuthenticationFilter.java) `sub` alanını e-posta olarak okur ve `X-User-Email`, `X-User-Id`, `X-User-Roles`, `X-Gateway-Secret` header'larını downstream'e geçirir.
- `X-User-Email` bağımlılığı user-service, debate-service, file-service ve notification-service HTTP auth filtrelerinde; debate ve notification WebSocket handshake/interceptor akışlarında da bulunuyor.
- [UserController](../../user-service/src/main/java/com/founder/userservice/controller/user/UserController.java) hesap silmeyi parola ile doğrular. [UserService](../../user-service/src/main/java/com/founder/userservice/service/user/UserService.java) kullanıcıyı hard-delete eder, refresh tokenlarını kullanıcı FK/cascade akışıyla temizler ve `USER_DELETED` outbox event'ini aynı transaction içinde yazar.
- PostgreSQL migration sayıları: user-service 10, debate-service 6, file-service 3, notification-service 2. Config Server'da user-service ve gateway yapılandırmaları zaten tutuluyor; gizli değerler repoya yazılmamalı.

## Platform akış matrisi

Provider istemci kaydı ve backend'e taşınan kanıt platforma göre ayrılır; başarılı doğrulamadan sonraki user-service onboarding ve uygulama JWT üretimi ortaktır.

| Provider/platform | İstemci kaydı ve hazırlık | API'ye taşınan kanıt | Backend doğrulaması |
|---|---|---|---|
| Google Android | Android OAuth client; package name ve debug, release, Play App Signing SHA-1 sertifikaları | Native SDK/Credential Manager'dan ID token | ID token imzası, `iss`, `aud`, `exp`, `sub`, `email_verified`; `aud` için mobil SDK'da backend/Web client ID olan `serverClientId` kullanılır |
| Google iOS | iOS OAuth client; gerçek bundle ID ve reversed-client-ID URL scheme | Google Sign-In SDK'dan ID token | Android ile aynı doğrulama; mobil token'ın `aud` değeri yapılandırılmış backend/Web client ID olmalı |
| Google backend audience | Google Web OAuth client ID'si yalnız native SDK `serverClientId` değeri ve backend audience olarak kullanılır; browser origins ve redirect URI yoktur | Android/iOS Google SDK'dan alınan ID token | Yalnız yapılandırılmış server audience kabul edilir; Google Web browser akışı yoktur |
| Apple iOS | iOS App ID ve Sign in with Apple capability | Identity token, authorization code, `rawNonce`; ilk yetkilendirmede dönen given/family name | JWKS/imza, `iss`, iOS App ID `aud`, `exp`, `sub`, nonce binding; authorization code Apple token endpoint'inde exchange edilir |

Google Android ve iOS native client ID'leri, Google ID token'ın backend tarafından kabul edilecek audience değeriyle aynı şey değildir. İki mobil SDK da `serverClientId` olarak Google Web/backend client ID'sini kullanır; user-service yalnız açıkça yapılandırılmış bu server audience değerini kabul eder. Backend, Android/iOS OAuth client ID'lerini sırf platform istemcisi oldukları için `aud` allowlist'ine eklemez. Mevcut Google client kayıtlarının türleri ve ID'leri bu kurulumla eşleştirilmelidir.

Google Web OAuth client ID'si bu backend audience amacıyla yapılandırılır; Google web uygulaması, browser origins, redirect URI, web client secret veya browser tabanlı giriş akışı oluşturulmaz.

## Onaylanmış mimari kararlar

| Alan | Karar |
|---|---|
| Sağlayıcılar ve platformlar | Android'de Google, iOS'ta Google ve Apple. Web uygulaması ve web sign-in kapsam dışıdır. OAuth akışını mobil istemci başlatır. |
| Google izinleri | `openid`, `email`, `profile`. Ek Google API izinleri ve offline erişim ilk sürümde yok. |
| Google istemcileri ve audience | Android ve iOS OAuth client kayıtları native kurulumlar içindir. Native SDK'lar `serverClientId` olarak Google Web/backend client ID'yi kullanır; backend token `aud` değerini yalnız bu server audience ile tam eşleştirir. Browser web akışı yapılandırılmaz. |
| Google Web client | Google Web OAuth client ID'si yalnız native `serverClientId`/backend audience değeridir. Authorized origins, redirect URI, authorization-code + PKCE, browser girişi veya web client secret bu üründe kullanılmaz. |
| Google e-posta doğrulaması | Provider'ın `email_verified` claim'i kullanılır; ek e-posta kodu istenmez. Gmail dışı/Workspace dışı adreslerde claim'in gerçek posta kutusu kontrolüne ilişkin sınırı kabul edilmiştir. |
| Kanonik kullanıcı | `users` tablosu kalır ve kullanıcıya ait servis içi verinin ana kaynağıdır. OAuth, users tablosunu değiştiren bir alternatif kullanıcı deposu oluşturmaz. |
| OAuth identity | Ayrı identity tablosu `users.id` alanına user-service içi FK taşır. Sağlayıcı + provider subject benzersizdir. |
| Parola | OAuth-only kullanıcıda password null olabilir. Password kayıt DTO'sunda parola zorunlu kalır; sahte/varsayılan parola oluşturulmaz. |
| E-posta | E-posta zorunlu ve benzersizdir; büyük/küçük harfe duyarsız benzersizlik DB constraint/index ile korunur. Gelen değerin harf büyüklüğü reddedilmez. Gmail nokta veya plus-address normalizasyonu yapılmaz. |
| Apple relay | Apple Hide My Email relay adresi kabul edilir ve user email'i olarak saklanır. Aynı app/team bağlamında relay adresinin normal bir hesap e-postası gibi ele alınması hedeflenir. |
| Relay ve hesap ayrışması | Onboarding profil alanlarını tamamlar; farklı provider e-postaları üzerinden açılmış iki hesabı birleştirmez. Linking olmadığı için aynı kişinin Apple relay hesabı ve farklı e-postalı Google/parola hesabı ayrı kullanıcı kayıtları olabilir; bu ilk sürümün kabul edilen davranışıdır. |
| E-posta değişimi | OAuth provider claim'i tamamlanmış onboarding sonrasında user email'ini otomatik güncellemez. E-posta değişimi mevcut e-posta doğrulama akışından yürür; OAuth-only hesaplarda parola kanıtının yerine uygun OAuth reauthentication kanıtı gerekir. |
| Otomatik/explicit linking | İkisi de yok. E-posta eşleşmesi hesaba bağlama yetkisi vermez. Çakışmada `AUTH_METHOD_CONFLICT` döner ve istemci mevcut giriş yöntemini önerir. |
| OAuth onboarding | Profil onboarding'i tamamlanmadan users/identity kaydı yaratılmaz. Tamamlanınca kullanıcı doğrudan `ACTIVE` olur; e-posta aktivasyon maili beklemez. |
| Onboarding durumu | `ACCOUNT_PENDING_ONBOARDING` bir client-routable error code'dur; DB alanı veya kalıcı pending hesap değildir. Geçici server onboarding token/session tutulmaz. |
| Password activation | Parola hesabı e-posta aktivasyonu tamamlanmadıysa istemci `ACCOUNT_PENDING_ACTIVATION` error code'u ile aktivasyon akışına yönelir. |
| JWT kimliği | JWT `sub` dahili user ID olur. E-posta JWT claim'i ve `X-User-Email` auth header bağımlılığı kaldırılır. Eski token uyumluluğu gerekmez; uygulama yayında değildir ve token kullanılmıyor. |
| Google provider tokenları | Google access/refresh tokenları saklanmaz. Yalnız kimlik doğrulama için ID token kullanılır. |
| Apple provider tokenı | Apple refresh token'ı provider revoke amacıyla şifreli saklanır; açık token loglanmaz veya API yanıtına yazılmaz. |
| Hesap dondurma | Mevcut davranış sürer: uygulama refresh tokenları iptal edilir, provider identity korunur; başarılı OAuth girişi hesabı aktive eder ve mevcut reactivation event akışı kullanılır. Provider izni dondurmada revoke edilmez. |
| Hesap silme | API uygulama oturumlarını kapatır, yerel kullanıcı/identity verisini siler ve mevcut `USER_DELETED` outbox sözleşmesini kullanır. Apple revoke denenir; başarısızlık yerel silmeyi durdurmaz. Google revoke API sorumluluğu değildir; platform istemcisi desteklediği yerde dener. |
| Hata sözleşmesi | Mevcut user-service `ExceptionResponse` ve `BusinessErrorCodes` kullanılır; yeni response şeması üretilmez. |
| Migration reseti | PostgreSQL migration geçmişleri servis bazında temiz başlangıç baseline'larına dönüştürülür. Tüm yeni ortamlar boş DB ile kurulacaktır; eski DB'lere bu baseline'lar uygulanmayacaktır. |

## Apple Developer Portal: Apple sprintinden önce tamamlanacaklar

Bu işlemler Apple üyeliği onaylanıp Certificates, Identifiers & Profiles erişimi açıldıktan sonra yapılır. Google ve ortak backend hazırlığı üyelik beklenirken ilerleyebilir; Apple'a özel entegrasyon bu ön koşullar tamamlanana kadar başlamaz.

### 1. Takım ve identifier planı

- Apple Developer Program üyeliğinin aktif olduğunu, Team ID'yi ve Certificates, Identifiers & Profiles erişimini doğrula. App ID, capability ve key işlemleri için Apple hesabında gerekli Account Holder/Admin yetkisi olmalı.
- iOS uygulamasının gerçek bundle ID'sini netleştir. Açık App ID oluştur veya var olanı doğrula; Sign in with Apple capability'sini etkinleştir ve ilk uygulama için primary App ID seç.
- Birden fazla ilişkili Apple uygulaması olacaksa diğer App ID'leri aynı primary App ID ile group et. İlişkilendirme, kullanıcı izninin aynı uygulama grubu için tutarlı olmasını sağlar.
- Apple iOS App ID, Team ID ve user-service'e izin verilecek Apple `aud` değerini yapılandırma envanterinde kaydet. Bu ID'ler sır değildir; private key değildir.

### 2. iOS App ID ve capability

- iOS uygulamasının App ID ve Sign in with Apple capability ayarlarını geliştirici hesabında doğrula. Bu entegrasyon için Services ID, browser domain'i veya callback URI gerekmez.

### 3. Server private key ve secret yönetimi

- Sign in with Apple için private key oluştur; `.p8` dosyası indirme anında bir kez alınabildiğinden güvenli secret storage'a koy ve yedekle.
- Key ID, Team ID ve iOS App ID değerlerini ayrı kaydet. Backend Apple client secret JWT'sini server tarafında bu key ile üretir veya güvenli key yönetim akışına bağlar.
- `.p8`, client secret JWT ve şifreleme anahtarı Git'e, loglara, issue'lara, Docker image katmanlarına veya bu plana yazılmaz. Config Server dosyalarında yalnız secret-manager/CI environment placeholder'ları bulunur.
- Apple refresh token encryption key'i DB'den ayrı saklanır. İlk uygulama katmanında JDK AES-GCM gibi mevcut runtime imkânları kullanılabilir; yeni dependency eklemeden önce gereksinim doğrulanır.

### 4. Hide My Email ve mail teslimatı

- Resend üzerinden gönderilen mailin From domain/adresini Apple Private Email Relay'e ekle.
- Domain için SPF ve DKIM doğrulamasını tamamla ve Apple relay adresine gerçek teslimat denemesi yap.
- Apple ilk onayda ad bilgisini sağlayabilir; sonraki girişlerde adın yeniden geleceğine güvenme. Zorunlu onboarding, user-service alanları olan ad, soyad, kullanıcı adı ve doğum tarihini toplar. Relay e-posta provider identity'nin kimliği değildir; e-posta yalnızca zorunlu, benzersiz user profil alanıdır.
- Apple ile gerçek adres ve Hide My Email seçeneğini ayrı ayrı dene; saklanan e-posta, mail teslimatı ve tekrar giriş davranışını doğrula. [Apple environment setup ve relay yapılandırması](https://developer.apple.com/documentation/signinwithapple/configuring-your-environment-for-sign-in-with-apple)

### 5. Apple server-to-server bildirimleri

Apple consent/revoke ve relay değişikliği bildirimleri Apple portalından yapılandırılabilir. İlk sürüm için provider revoke'i kullanıcı silme isteğinde yürütme kararı alındı; Apple bildirim endpoint'i bu MVP'nin bloklayıcı parçası değildir. İleride Apple tarafında kullanıcının uygulama dışından izni kaldırmasını veya relay yönlendirmesini anında uygulamak gerekirse ayrı kapsam olarak eklenir.

## Katmanlı sprint planı

Her sprint tek bir gözden geçirilebilir iş dilimi olarak açılır. Sprint içindeki servis baseline'ları ve cross-service JWT değişikliği ayrı PR'lara bölünür. Bir PR birden fazla PostgreSQL servisinin migration geçmişini birlikte yeniden yazmaz. Her sprint sonunda ilgili servis talimatlarındaki build/test komutları ve API/event sözleşmesi gözden geçirilir; bu yol haritası oluşturulurken kod veya test değiştirilmemiş/çalıştırılmamıştı.

### Sprint 1 — PostgreSQL baseline ve user identity modeli

**Amaç:** Migration resetini küçük servis dilimlerine ayırmak ve OAuth veri modelini user-service'in yeni başlangıç şemasına dahil etmek.

**PR 1A: user-service**

- Mevcut V1–V10 şemasını temiz kurulum sağlayan, entity/şema katmanlarına göre sıralı ve ayrı version migration dosyalarından oluşan bir başlangıç baseline'ında yeniden kur; enumlar, role seed kayıtları, user/profile/token/refresh token/outbox/social/club/moderation tabloları, FK'ler ve query indexleri korunmalı.
- `users.email` için case-insensitive unique index oluştur; e-posta değerinin gösterim biçimini saklarken sorgu ve unique constraint'te lowercase karşılaştırma uygula.
- `users.password` null olabilir hale gelsin; parola kayıt/şifre değiştirme akışlarının validasyonları yine zorunlu parola gerektirsin.
- OAuth identity tablosunu tasarlanan nihai modelle ekle: local `users.id` FK, provider, sabit provider subject, benzersiz `(provider, subject)`, Apple refresh token ciphertext alanı. Google provider tokenı için alan/secret oluşturma.
- Entity ilişkisi ve baseline aynı PR'da `ddl-auto: validate` ile tutarlı olacak şekilde değişsin. Provider enum'unun DB'de enum mu text/check constraint mi olacağı mevcut servis şema yaklaşımıyla seçilir; API'de yalnız GOOGLE ve APPLE kabul edilir.

**PR 1B: debate-service**, **PR 1C: file-service**, **PR 1D: notification-service**

- Her servis kendi geçmişini ayrı PR'da temiz başlangıç sağlayan, şema katmanlarına göre sıralı migration dosyalarına indirger: debate V1–V6, file V1–V3, notification V1–V2.
- Mevcut tablolar, enumlar, FK davranışları, indeksler ve gerekli seed/backfill sonucu olan son şema korunur. Özellikle debate tag seed'i ve file metadata'nın nihai `updated_at` durumu kaybolmaz.
- Bu servislerde OAuth kaynaklı alan veya cross-service FK eklenmez.

**Sınır ve çıkış ölçütü:** Eski migration dosyaları yalnızca tüm hedef ortamların boş DB ile kurulacağı ve CI/CD'nin yeni database oluşturacağı doğrulandıktan sonra değiştirilecek. Agent DB temizliği çalıştırmaz. Her servis ayrı boş PostgreSQL veritabanında migration alabilmeli ve JPA şemasıyla doğrulanabilmeli. Tarihsel dev/prod verisini taşıma kapsam dışıdır.

### Sprint 2 — JWT subject geçişi ve downstream auth sadeleştirme

**Amaç:** E-postanın JWT ve gateway kimlik aktarımından çıkarılması.

- user-service JWT üretiminde `sub` dahili `userId` olur. Gateway için kanonik kimlik kaynağı `sub` olur; e-posta subject veya email claim'i olarak taşınmaz. `authorities` kalır. Mevcut `userId` custom claim'i kaldırılır; userId claim'i `sub` ile çelişemez.
- api-gateway subject'i `Integer userId` olarak okur; `X-User-Id`, `X-User-Roles`, `X-Gateway-Secret` gönderir. `X-User-Email` üretimi ve JWT'den email çıkarma kaldırılır.
- user-service, debate-service, file-service ve notification-service HTTP `HeaderAuthFilter`/principal sözleşmelerinden e-posta alanını kaldırır. debate ve notification WebSocket handshake/interceptor akışları da yalnız gerekli userId/role/session verisini taşır.
- Email içeren user lifecycle event payload'ları sırf JWT claim'i kaldırılıyor diye silinmez; event tüketicileri ve e-posta akışları kendi sözleşmelerini korur.
- Kod PR'ları issuer/gateway, downstream HTTP filtreleri ve WebSocket olarak ayrılabilir; deploy JWT formatının eski tokenlarla uyumsuz olması nedeniyle birlikte yapılır. Uygulama yayında olmadığı için eski JWT fallback'i eklenmez.

**Çıkış ölçütü:** Her downstream HTTP ve WebSocket auth zinciri userId ile çalışır; hiçbir auth filtresi email header'ı zorunlu tutmaz. Refresh token rotation yeni JWT formatı üretir.

### Sprint 3 — OAuth API sözleşmesi ve ortak doğrulama sınırı

**Amaç:** Google/Apple akışlarının kullanacağı ortak, provider-bağımsız user-service davranışını sabitlemek.

- Public `/auth/**` altında provider sign-in ve onboarding request/response sözleşmeleri tanımlanır. Mevcut gateway public-path ve IP bazlı `/auth/**` rate limit korunur. Endpoint isimleri API sözleşmesi PR'ında belirlenir; davranış provider'a göre dağınık controller koduna kopyalanmaz.
- Provider ID token doğrulama issuer, signature/JWKS, audience, expiration ve provider subject alanlarını kontrol eder. Google'da Android/iOS client kayıtları native kurulum içindir; iki platformun backend audience değeri Google Web `serverClientId` olur. Apple için yalnız native iOS App ID audience'i allowlist edilir. Provider e-postası kimlik anahtarı yapılmaz.
- Native OAuth denemelerinde nonce her authorization isteğine özel üretilir ve ID token claim'iyle raw veya SHA-256 hash dönüşümüne göre eşleştirilir. Nonce ve provider credential loglanmaz. Sunucu nonce durumu saklamadığı için bu eşleşme tek başına tekrar oynatmayı engellemez; Apple code exchange sonraki Apple iOS sprintinde uygulanır.
- Mevcut registration alanlarından firstName, lastName, userName ve birthDate OAuth onboarding'de de alınır. E-posta provider token'ından alınır ve onboarding request'iyle değiştirilemez; parola alanı yoktur.
- Eşleşen identity varsa kullanıcı giriş yapar. Yeni identity ve daha önce kullanılan case-insensitive email varsa `AUTH_METHOD_CONFLICT` döner. Email çakışmıyorsa onboarding tamamlanmadan kayıt yazılmaz ve `ACCOUNT_PENDING_ONBOARDING` döner.
- Google `email_verified` false ise provider kimliğiyle oturum açılmaz ve `PROVIDER_EMAIL_UNVERIFIED` döner. Yeni identity için provider e-posta claim'i yoksa client'tan serbest e-posta kabul edilmez; `PROVIDER_EMAIL_REQUIRED` döner. Var olan provider identity tekrar girişte email claim'i göndermese de saklı user e-postası kullanılabilir.
- Client onboarding'i tamamlamak için güncel provider credential'ını ve profil alanlarını yeniden gönderir. Credential süresi dolduysa client OAuth'u tekrar başlatır. Sunucuda onboarding token/session veya pending account tutulmaz.
- `ACCOUNT_PENDING_ONBOARDING`, `ACCOUNT_PENDING_ACTIVATION`, `AUTH_METHOD_CONFLICT`, `PROVIDER_EMAIL_UNVERIFIED` ve `PROVIDER_EMAIL_REQUIRED` mevcut user-service `BusinessErrorCodes` ve `ExceptionResponse` sözleşmesine eklenir. Symbolic `code` client branching için stabil kalır; numeric business code user-service aralığındaki boşluğa göre belirlenir.
- Provider credential'ları loglanmaz; auth endpoint'leri parola reset ve aktivasyon yanıtları gibi hesap varlığı/e-posta bilgisi sızdırmama kurallarını korur.

**Çıkış ölçütü:** API sözleşmesi, onboarding geçişi, collision davranışı ve error response şeması Swagger'da görünür ve Google/Apple adapter'ları için aynı user-domain servislerini kullanır.

### Sprint 4 — Google native vertical slice (Android + iOS)

**Amaç:** Google ile Android ve iOS'ta yeni kullanıcı onboarding'i ve mevcut kullanıcı girişini açmak.

- Android Credential Manager/native Google SDK ve iOS Google Sign-In SDK'dan Google ID token alınır; iki istemci de backend/Web OAuth client ID'sini `serverClientId` olarak kullanır. User-service imza/JWKS, `iss`, sabit `aud`, `exp`, `sub` ve `email_verified` claim'lerini doğrular.
- Android OAuth client kaydında package name ile debug, release ve Play App Signing SHA-1 parmak izleri; iOS kaydında bundle ID ve reversed client ID URL scheme doğrulanır.
- Yeni Google identity'de email claim'i `email_verified` kararıyla değerlendirilir; ek e-posta OTP akışı yoktur. Google claim'i onboarding sonrası user email'ini sessizce değiştirmez.
- Email conflict varsa `AUTH_METHOD_CONFLICT`; yoksa `ACCOUNT_PENDING_ONBOARDING`. Tam onboarding tek transaction içinde ACTIVE user, profile, identity, USER_CREATED outbox event ve uygulama access/refresh tokenlarını oluşturur.
- Var olan identity ile login app JWT + opaque refresh token döndürür. Deactivated kullanıcı mevcut reactivation event davranışıyla aktive edilir.
- Google refresh/access token saklanmaz; yalnız user-service uygulama refresh tokenı saklanır.

**Çıkış ölçütü:** Gerçek Android/iOS cihazlarından alınan tokenlar aynı, yapılandırılmış backend `aud` ile doğrulanır; yanlış audience, imza, süre ve email conflict hataları client error contract'ına uyar. Android debug, release ve Play App Signing SHA-1 kayıtları ayrı ayrı doğrulanır.

### Sprint 5 — Apple native iOS vertical slice

**Amaç:** Apple iOS native akışını App ID ve capability üzerinden tamamlamak.

- Apple ID token imza/JWKS, issuer, native App ID audience, expiry, subject ve nonce binding kontrollerinden geçer. rawNonce/nonce eşleşmesi SDK'nın tanımlı nonce gösterimine göre doğrulanır.
- İstemci authorization code'u, ID token'ı ve transient `rawNonce` değerini gönderir. Backend token exchange sonrası Apple'dan dönen tokenı ve subject eşleşmesini kontrol eder; code tek kullanımlıdır.
- Apple subject identity anahtarıdır. Relay e-posta onboarding sırasında zorunludur; provider adı sonraki authorization'da gelmeyebilir. Kullanıcı adı ve doğum tarihi Apple'dan beklenmez.
- Yeni hesapta Apple authorization code ilk onboarding tamamlanırken backend'e iletilip Apple token endpoint'inde exchange edilir. Böylece eksik onboarding sırasında server-side geçici token/session tutulmaz. Authorization code süresi dolarsa kullanıcı tekrar Apple authorization başlatır ve onboarding formu kaldığı yerden devam eder.
- Alınan Apple refresh token encryption key'iyle şifrelenerek identity'ye bağlı saklanır. Açık token yanıt, log, event veya başka servise çıkmaz.
- Aynı e-posta başka password/Google hesabında varsa otomatik bağlama yapılmaz; `AUTH_METHOD_CONFLICT` döner.

**Çıkış ölçütü:** iOS App ID audience'i çalışır; hide-my-email kullanıcısı zorunlu profile onboarding'i tamamlayabilir; tekrar giriş ilk authorization'daki ada bağlı kalmaz. Apple portal ön koşulları bu sprintten önce tamamlanmış olmalıdır.

### Sprint 6 — Kapsam dışı platformlar

Apple Android/browser akışı ve Google/Apple web uygulaması girişleri bu ürün kapsamına dahil değildir. Apple için Services ID, web origin'i, domain doğrulaması veya callback URI oluşturulmaz. Google Web OAuth client ID'si yalnız Android/iOS native SDK'larının `serverClientId` ve backend audience değeridir.

### Sprint 7 — Password uyumluluğu ve hesap lifecycle'ı

**Amaç:** OAuth-only hesapların password/e-posta ve deletion edge case'lerini mevcut user lifecycle'ına bağlamak.

- Password ile register/activate/authenticate/refresh/logout davranışı korunur. `PENDING_ACTIVATION` password hesabı `ACCOUNT_PENDING_ACTIVATION` ile client'a yönlendirilir. OAuth hesap onboarding bitince ACTIVE olur ve activation email beklemez.
- Forgot-password cevabı generic kalır. OAuth-only kullanıcı için reset endpoint'i parola oluşturmaz; istemci sağlayıcı girişine yönlendirir. Password endpoint'leri null password ile hata vermeden uygun domain response döner.
- OAuth-only email değişimi mevcut email-change confirmation akışını kullanır; parola kanıtı yerine ilgili provider için güncel reauthentication kanıtı alınır. Yeni email unique index ile case-insensitive çakışma kontrolünden geçer.
- Silme isteğinde mevcut app JWT'ye ek olarak taze provider ID token'ı, raw nonce ve tek kullanımlık authorization code alınır. ID token doğrulaması, identity subject eşleşmesi ve provider token exchange sonucu aynı kullanıcı identity'sini kanıtlamalıdır. Eksik, süresi dolmuş, tekrar kullanılmış veya exchange edilemeyen code ile silme yapılmaz; mobil istemci kullanıcıyı yeniden sağlayıcı doğrulamasına yönlendirir. Password hesabı mevcut parola kanıtı ile devam eder.
- Google istemcisi backend'e `serverAuthCode`, Apple istemcisi Apple authorization code gönderir. Token exchange sonucu gelen ID token tekrar doğrulanır; subject ilk ID token ve kayıtlı `(provider, subject)` identity ile eşleşmelidir.
- Local deletion app refresh tokenlarını revoke eder, OAuth identity ve Apple ciphertext dahil user-service verisini hard-delete eder, `USER_DELETED` outbox event'i ve yalnız şifrelenmiş revoke tokenını içeren geçici revoke job'ını aynı transaction'da yazar. Job satırında user ID, e-posta, subject veya açık token bulunmaz.
- Revoke worker DB transaction'ı dışında Apple/Google revoke endpoint'ini çağırır. Network, timeout, 429 ve 5xx hatalarında sınırlı backoff ile yeniden dener; başarıda, kalıcı 4xx hatasında veya süre/deneme sınırı dolunca job ve ciphertext fiziksel olarak silinir. Revoke çağrısının sonraki hatası yerel silmeyi durdurmaz.
- Deactivate akışında user-service app refresh tokenlarını revoke eder ve `USER_DEACTIVATED` event'ini yayınlar. OAuth identity ve Apple provider tokenı korunur. Geri girişte `USER_REACTIVATED` event'i üretilir; mevcut account-deactivation semantics korunur.

**Çıkış ölçütü:** Password ve OAuth hesapları için hata kodları client tarafından ayrıştırılabilir; provider revoke erişilemezliği deletion işlemini askıda bırakmaz. Cross-service deletion davranışı [06-account-deactivation-and-erasure.md](06-account-deactivation-and-erasure.md) sözleşmesini bozmaz.

### Sprint 8 — Mobil release ve CI/CD cutover hazırlığı

**Amaç:** Provider yapılandırması, dokümantasyon ve yeni DB/token formatı rollout'unu tamamlamak.

- Google Android/iOS client kayıtları ile mobil ID tokenlarda kullanılacak Google Web `serverClientId`/audience değerleri environment bazında Config Server'da ayrıştırılır. Apple iOS bundle ID audience'i de tanımlanır. Apple `.p8` private key ve Apple token encryption key CI/CD secret store'dan gelir; gerçek değerler Config Server YAML, Compose YAML, Git veya Docker image'a commit edilmez.
- OAuth property'leri [Config Server `user-service.yml`](../../config-server/src/main/resources/configs/user-service.yml) ve gerekiyorsa `user-service-prod.yml` üzerinden tanımlanır. user-service Config Server'dan config çektiği için secret değerlerinin ayrıca servisin process environment'ına aktarılması gerekir. Gerçek Compose tanımında user-service [docker-compose.yaml](../../docker-compose.yaml) içinde yer alır; [docker-compose.dev.yaml](../../docker-compose.dev.yaml) yalnız geliştirme port eşlemeleri overlay'idir ve user-service environment'ını tanımlamaz. Coolify/CI değişkenlerini eklemek tek başına yeterli değildir; Compose interpolation ve container aktarımı da yapılmalıdır.
- Swagger; provider login, onboarding ve error response sözleşmelerini açıklar. Mobil istemci ekibine Android Google ve iOS Google/Apple credential gereksinimleri verilir.
- JWT issue/validation cutover'ı gateway ve downstream servislerle aynı release penceresinde yapılır. Yeni uygulama sürümü yalnız userId-sub token üretip kabul eder.
- Yeni CI/CD ortamı boş PostgreSQL DB'leri oluşturur ve her servis baseline'ını uygular. Mevcut ortam verisi taşınmayacağı bu planın sabit varsayımıdır.
- Mevcut service dev scripts üzerinden compile/test gates ilgili değişikliklerin tamamlandığı sprintte çalıştırılır. Test/build komutları repo talimatlarında belirtilen scripts/dev.sh üzerinden yürütülür.

**Çıkış ölçütü:** Temiz DB ile servisler başlar; Google native tokenları yapılandırılmış Web `serverClientId` audience'iyle, Apple iOS tokenları bundle ID audience'iyle doğrulanır; gerekli secret'lar user-service container'ına güvenli biçimde ulaşır; password ve mobil OAuth girişleri aynı userId-temelli API auth zincirini kullanır.

## Sprint bağımlılık sırası

```text
Apple portal ön koşulları ────────────────────────────────────────┐
                                                                 v
Sprint 1: service bazında layered baseline + OAuth identity şeması -> Sprint 2: JWT subject/header geçişi
                                                               |
                                                               v
                                                Sprint 3: ortak OAuth API/validation
                                                    /                    \
                                                   v                      v
                                  Sprint 4: Google native      Sprint 5: Apple iOS native
                                          |                               |
                                          └──────────┬────────────────────┘
                                                     v
                                      Sprint 7: lifecycle -> Sprint 8: mobile cutover
```

Google Android/iOS akışı Apple üyeliğini beklemez. Apple iOS akışı Apple Developer hesabındaki App ID ve capability hazırlığına bağlıdır.

## Uygulama ilkeleri ve kapsam dışı kalanlar

- Bir sprint veya PR tek ana sorumluluk taşır. Dört servis migration baseline'ı tek dev PR'da birleştirilmez.
- Servisler arası sync REST çağrısı eklenmez; user lifecycle değişiklikleri mevcut PG-first outbox/Debezium/Kafka akışında kalır.
- JWT kimlik geçişi email'i auth header'ından kaldırır; user lifecycle event'leri, e-posta gönderimi veya client profil response'ları ayrı gerekçe olmadan email alanından arındırılmaz.
- Provider imzası veya OAuth client-secret üretimi için kriptografi elle uygulanmaz; mevcut ve bakımı yapılan kütüphaneler kullanılır. Yeni Maven dependency mevcut kurallara göre ayrıca kararlaştırılır; mevcut JJWT/JDK imkanları yetersizse bu karar uygulama başlamadan görünür hale getirilir.
- Otomatik linking, explicit linking, hesap birleştirme ve pending-onboarding DB status'u ilk sürüme dahil değildir. Provider erişim tokenı kalıcı kullanıcı identity'sinde saklanmaz; hesap silme sırasında yalnız şifreli ve kısa ömürlü revoke job'ında tutulur.
- Apple server-to-server consent/relay notification endpoint'i ilk sürümde zorunlu değildir; gereksinim doğarsa ayrı roadmap öğesi açılır.
- Migration reseti için hiçbir agent veya sprint işi mevcut DB üzerinde `flyway clean` çalıştırmaz. Yeni DB'ler CI/CD veya insan tarafından hazırlanır.

## Resmi provider hazırlık kaynakları

- [Google backend authentication](https://developers.google.com/identity/sign-in/web/backend-auth)
- [Google OpenID Connect](https://developers.google.com/identity/openid-connect/openid-connect)
- [Google OpenID Connect reference](https://developers.google.com/identity/openid-connect/reference)
- [Apple Sign in with Apple authentication](https://developer.apple.com/documentation/signinwithapple/authenticating-users-with-sign-in-with-apple)
- [Apple authorization request and nonce](https://developer.apple.com/documentation/signinwithapplerestapi/request-an-authorization-to-the-sign-in-with-apple-server)

- [Sign in with Apple ortam yapılandırması](https://developer.apple.com/documentation/signinwithapple/configuring-your-environment-for-sign-in-with-apple)
- [Sign in with Apple capability ve primary/grouped App ID'ler](https://developer.apple.com/help/account/capabilities/about-sign-in-with-apple/)
- [Apple App ID kaydı](https://developer.apple.com/help/account/identifiers/register-an-app-id/)
- [Apple private key oluşturma](https://developer.apple.com/help/account/keys/create-a-private-key/)
- [Apple hesap silme ve token revoke rehberi](https://developer.apple.com/documentation/technotes/tn3194-handling-account-deletions-and-revoking-tokens-for-sign-in-with-apple)
