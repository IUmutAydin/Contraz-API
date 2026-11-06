# OAuth Mobil İstemci Entegrasyonu

Bu doküman Android Google ve iOS Google/Apple girişlerinin mobil istemcide uygulanmasını anlatır. Web OAuth bu sürümün kapsamında değildir.

## İstemci kaydı ve uygulama ayarları

### Google Android

1. Google Cloud projesinde Android türünde OAuth istemcisi oluşturun. Android application ID/package name ve imza sertifikasının SHA-1 değerleri Google kaydıyla eşleşmelidir. Debug, release ve Google Play App Signing sertifikaları için gereken Android OAuth client kayıtlarını oluşturun; her kayıt uygulamanın gerçek package name ve imza SHA-1 değerine uymalıdır.
2. Aynı projede Web application türünde bir OAuth istemcisi backend/server client olarak oluşturulur. Bu istemcinin **client ID** değerini Android Google SDK'nın `serverClientId` ayarına verin. Android istemcisinin kendi client ID'sini backend audience değeri olarak kullanmayın.
3. Giriş için `openid`, `email` ve `profile` kapsamlarını isteyin. Kullanıcının e-posta claim'i doğrulanmış olmalıdır.

### Google iOS

1. Google Cloud projesinde iOS türünde OAuth istemcisi oluşturun; iOS Bundle ID ve uygulamadaki reversed-client-ID URL scheme eşleşmelidir.
2. Backend/server Web client ID değerini iOS Google Sign-In SDK'nın server client ID ayarına da verin. iOS istemcisinin kendi client ID'si backend audience değeri değildir.
3. Giriş için `openid`, `email` ve `profile` kapsamlarını isteyin.

Google Android/iOS native istemcileri ID token üretir. User-service imza, issuer, süre, nonce ve audience kontrollerini yapar; uygulama ID token claim'lerine bakarak kullanıcıyı kendisi doğrulanmış saymamalıdır.

### Apple iOS

1. Apple Developer hesabında uygulamanın açık Bundle ID'sine sahip App ID'sinde **Sign in with Apple** capability'sini açın.
2. Xcode uygulama target'ında aynı capability/entitlement'ı etkinleştirin.
3. Native Sign in with Apple isteğinde nonce kullanın ve sonucundaki identity token ile authorization code'u alın. `APPLE_IOS_BUNDLE_ID`, token audience'ıyla eşleşmelidir.
4. Ad ve soyadı Apple'ın döndürdüğü ilk yetkilendirme bilgisinden ön doldurabilirsiniz; onboarding formu eksik profil alanlarını kullanıcıdan alabilmelidir.

Apple Team ID, Key ID ve `.p8` private key sunucu yapılandırmasıdır; mobil binary'ye koymayın.

İki operasyonel not:

- Apple Private Relay'i e-posta gizleme için kullanan Apple hesapları `@privaterelay.appleid.com` relay adreslerine e-posta iletir; bu iletim yalnız user-service e-posta göndericisinin (Resend) domain doğrulaması yapılmış sender domain'inden çıkarsa çalışır. Kayıt/aktivasyon email gönderimi için sender domain SPF/DKIM doğrulaması kurulumda mutlaka tamamlanmalıdır.
- `.p8` key ve OAuth revocation encryption key (Apple token revoke kuyruğu için) Coolify secret'ları olarak user-service ortamına provize edilir; secret yönetimi ve rolling deploy sırası için [deployment runbook](../operations/deployment/COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md) izlenir.

## Nonce ve token işleme

Her provider giriş denemesi için kriptografik olarak rastgele, yeni bir nonce üretin. `rawNonce` 16-256 karakter olmalıdır. Provider SDK'sına nonce değerini SDK'nın istediği biçimde verin; uygulama özgün, hash edilmemiş nonce değerini `rawNonce` olarak aynı isteğin parçası halinde backend'e gönderir. Bu nonce'ı başka giriş denemesinde tekrar kullanmayın.

Provider'ın identity token'ını uygulama backend'e HTTPS üzerinden iletir. Provider token'larını, authorization code'larını ve nonce'ları loglamayın veya kalıcı uygulama deposuna yazmayın. User-service provider token'ını doğrular ve uygulamanın kendi access/refresh token çiftini döndürür. Uygulama token çifti mevcut parola girişi akışındaki güvenli saklama yöntemiyle (iOS Keychain / Android güvenli credential saklama) saklanmalıdır.

## Giriş akışı

### Mevcut hesabın girişi

`POST /api/v1/auth/oauth/sign-in`

```json
{
  "provider": "GOOGLE",
  "identityToken": "<Google ID token>",
  "rawNonce": "<bu deneme için oluşturulan özgün nonce>"
}
```

`provider` değeri `GOOGLE` veya `APPLE` olur. Başarılı cevap, mevcut parola girişiyle aynı `AuthenticationResponse` biçimindedir:

```json
{
  "token": "<uygulama access JWT>",
  "refreshToken": "<uygulama refresh token>",
  "roles": ["USER"]
}
```

OAuth sign-in request'indeki `authorizationCode` alanı opsiyoneldir. Hesap silme kanıtı için aşağıdaki gibi yeni bir authorization code gerekir.

### Yeni hesap onboarding'i

Kullanıcıya ait `(provider, subject)` henüz kayıtlı değilse sign-in isteği `ACCOUNT_PENDING_ONBOARDING` (`code`, `businessErrorCode: 308`, HTTP 409) ile sonuçlanır. Bu cevap kalıcı pending kullanıcı veya onboarding session oluşturmaz. İstemci onboarding ekranını açar ve henüz geçerli olan kimlik kanıtıyla şu endpoint'i çağırır:

`POST /api/v1/auth/oauth/onboarding`

Onboarding ekranında GET /api/v1/auth/legal-documents/current ile yayımlanmış belge bağlantılarını ve sürümlerini alın. Şu an legal kabul isteğe bağlıdır; endpoint boş liste dönerse kabul alanı göndermeden onboarding'e devam edin. Belgeler mevcutsa kullanıcı açıkça kabul ettiğinde güncel değerleri isteğe ekleyin. OAuth onboarding de 18+ yaş şartını uygular.

```json
{
  "provider": "APPLE",
  "identityToken": "<Apple identity token>",
  "rawNonce": "<aynı authorization denemesinin özgün nonce değeri>",
  "firstName": "Ada",
  "lastName": "Yılmaz",
  "userName": "ada_yilmaz",
  "birthDate": "2000-05-20",
  "legalAcceptance": {
    "documents": [
      {
        "documentKey": "TERMS_OF_SERVICE",
        "version": "2026-10-10",
        "locale": "tr-TR"
      },
      {
        "documentKey": "COMMUNITY_GUIDELINES",
        "version": "2026-10-10",
        "locale": "tr-TR"
      }
    ]
  }
}
```

Onboarding alanları:

- `firstName`: 2-50 karakter.
- `lastName`: 2-50 karakter.
- `userName`: 3-30 karakter; yalnızca ASCII harf, rakam ve `_` kullanılır.
- `birthDate`: geçmiş bir tarih ve kullanıcının en az 18 yaşında olması gerekir (`YYYY-MM-DD`).
- `authorizationCode`: opsiyoneldir ve giriş/onboarding sırasında backend tarafından kullanılmaz.

Başarılı onboarding kullanıcıyı doğrudan aktive eder ve access/refresh token çifti döndürür. Kullanıcı adı başkası tarafından alınmışsa uygun hata kodunu gösterin ve yeni kullanıcı adı aldırın.

### Giriş hatalarının istemcide ele alınması

API hata zarfındaki stabil `code` alanına göre yönlendirme yapın; numeric `businessErrorCode` servis kataloğunda ek referanstır. `message` alanını programatik karar veya yerelleştirilmiş kullanıcı metni olarak kullanmayın.

| `code` (`businessErrorCode`) | Anlamı | İstemci davranışı |
|---|---|---|
| `ACCOUNT_PENDING_ONBOARDING` (`308`) | Yeni provider identity | Profil, yaş ve legal kabul bilgilerini alıp onboarding endpoint'ini çağırın. |
| `AUTH_METHOD_CONFLICT` (`312`) | Aynı email zaten kayıtlı; parolalı veya başka bir provider hesabına ait olabilir | Hesapları otomatik bağlamayın; kullanıcıya mevcut hesabının kendi giriş yöntemiyle (ör. parola) giriş yapmasını ya da erişimi geri almak için destekle iletişime geçmesini gösterin. |
| `PROVIDER_EMAIL_UNVERIFIED` (`313`) | Provider email doğrulanmamış | Doğrulanmış email sağlayan provider hesabıyla yeniden giriş isteyin. |
| `PROVIDER_EMAIL_REQUIRED` (`314`) | Provider email claim'i yok | Email claim'i olan provider hesabı seçmesini isteyin. |
| `PROVIDER_TOKEN_INVALID` (`315`) | Kimlik kanıtı geçersiz veya süresi dolmuş | Provider girişini yeniden başlatıp yeni token ve nonce alın. |
| `OAUTH_PROVIDER_CONFIGURATION_INVALID` (`318`) | Sunucu yapılandırma hatası | Genel hata gösterin; otomatik tekrarlamayın. |
| `OAUTH_PROVIDER_KEYS_UNAVAILABLE` (`319`), `OAUTH_PROVIDER_UNAVAILABLE` (`357`) | Provider anahtarları veya provider geçici olarak kullanılamıyor | Geçici hata gösterin; eski authorization code'u tekrar kullanmayın. |
| `AGE_REQUIREMENT_NOT_MET` (`360`) | Hesap 18+ şartını karşılamıyor | Onboarding'i durdurun; doğum tarihini değiştirmeye yönlendirmeyin. |
| `LEGAL_DOCUMENTS_UNAVAILABLE` (`361`) | Güncel belge metadata'sı sunucuda hazır değil; zorunluluk açık | Onboarding'i durdurun; hardcoded/önbellekteki eski belgeyle tekrar denemeyin. Şu an zorunluluk kapalıyken endpoint boş liste döner. |
| `LEGAL_DOCUMENT_VERSION_MISMATCH` (`362`) | Formdaki sürüm/locale artık güncel değil; zorunluluk açık | Güncel metadata'yı yeniden alın ve kullanıcıdan güncel belgeyi açıkça kabul etmesini isteyin. |
| `LEGAL_ACCEPTANCE_REQUIRED` (`363`) | Zorunlu kabul eksik; zorunluluk açık | Eksik belgeyi açık onaylatın ve isteği yeniden gönderin. |

E-posta eşleşmesi hesap bağlama izni değildir. İlk sürümde otomatik veya kullanıcı tarafından başlatılan hesap bağlama/birleştirme yoktur.

## OAuth hesabını kalıcı silme

OAuth ile açılmış hesapların silinmesi için kullanıcının uygulamada oturumu açık olmalıdır. Mevcut uygulama access token'ını `Authorization: Bearer <token>` başlığına koyun. Kullanıcıdan provider ile yeniden doğrulama isteyin ve **yeni** identity token ile bu token için üretilen raw nonce'ı alın. Ayrıca aynı provider hesabına ait, taze ve kullanılmamış server authorization code alın. Sign-in/onboarding sırasında alınmış veya daha önce kullanılmış authorization code'u göndermeyin. Flutter `google_sign_in` sürüm 7 ve sonrasında server authorization code'u `authorizeServer()` adımıyla ayrı alır; bu kodu aynı Google hesabı için yeni doğrulamanın hemen ardından isteyin.

Doğru native provider akışını seçmek için önce `GET /api/v1/user/me` yanıtındaki `loginMethods` alanını okuyun. OAuth giriş yöntemini (`GOOGLE` veya `APPLE`) `oauthProof.provider` alanında kullanın. `PASSWORD` dönerse mevcut parola kanıtı akışını kullanın.

`DELETE /api/v1/user/me`

```json
{
  "password": null,
  "oauthProof": {
    "provider": "GOOGLE",
    "identityToken": "<yeniden doğrulama sırasında alınan ID token>",
    "rawNonce": "<yeniden doğrulama için yeni nonce>",
    "authorizationCode": "<tek kullanımlık yeni Google server auth code>"
  }
}
```

Google için `authorizationCode` alanına server authorization adımından alınan kod; Apple için yeni Apple authorization code konur. Silme isteği provider token exchange yaptığı için kodların taze ve kullanılmamış olması gerekir. Backend nonce'ı gönderilen identity token üzerinde doğrular; exchanged token'ın imza, issuer, audience, süre ve subject claim'lerini doğrular ve subject'in gönderilen identity token ile aynı olduğunu denetler. Exchanged token üzerinde raw nonce eşitliği aranmaz. Kanıt eksikse veya başka hesaba aitse hesap silinmez.

`204 No Content` cevabı yerel hesap silme işleminin tamamlandığını gösterir. Provider token revoke işlemi sunucu tarafında kuyruklanıp yeniden denenir; istemci provider token'ını kendisi saklamaz veya revoke job'ını yönetmez. Başarıdan sonra istemcideki uygulama access/refresh token'larını ve kullanıcı oturumunu temizleyin.

Silme hatalarında `code` ile yönlendirme yapın; numeric `businessErrorCode` servis kataloğu referansıdır.

| `code` (`businessErrorCode`) | İstemci davranışı |
|---|---|
| `PROVIDER_TOKEN_INVALID` (`315`) | Aynı provider ile yeniden doğrulama başlatın; o işlemden alınan yeni identity token, eşleşen raw nonce ve kullanılmamış authorization code'u birlikte gönderin. |
| `OAUTH_DELETION_PROOF_REQUIRED` (`355`) | Provider ile yeniden doğrulatıp yeni nonce ve authorization code alın. |
| `OAUTH_DELETION_IDENTITY_MISMATCH` (`356`) | Silme işlemini durdurun; doğru mevcut hesapla yeniden doğrulama isteyin. |
| `OAUTH_PROVIDER_UNAVAILABLE` (`357`) | Kullanıcıya geçici hata gösterin; eski tek kullanımlık kodu tekrar göndermek yerine gerektiğinde yeniden doğrulatın. |

## Gizli değerler ve istemci sınırı

Mobil uygulamaya Google client secret, Apple `.p8` private key veya OAuth revocation encryption key eklemeyin. Google server client ID mobil SDK'da kullanılsa da secret değildir; client secret yalnız user-service/Coolify ortamında bulunur. Uygulama yalnız provider'ın mobil istemci kimliklerini ve backend/server client ID'sini kendi platform yapılandırmasında kullanır.

Bu belge Android Google ve iOS Google/Apple akışları içindir. Browser origin, web callback/redirect URI, Apple Services ID veya web token/cookie akışı tanımlamaz.

## Resmi provider rehberleri

- [Google Android backend authentication](https://developers.google.com/identity/sign-in/android/backend-auth)
- [Google Android istemci imzası ve SHA-1](https://developers.google.com/android/guides/client-auth)
- [Google iOS server client ID kurulumu](https://developers.google.com/identity/sign-in/ios/start-integrating)
- [Google iOS server authorization code](https://developers.google.com/identity/sign-in/ios/offline-access)
- [Apple Sign in with Apple capability kurulumu](https://developer.apple.com/documentation/xcode/configuring-sign-in-with-apple)
- [Apple App ID capability yönetimi](https://developer.apple.com/help/account/identifiers/enable-app-capabilities)
