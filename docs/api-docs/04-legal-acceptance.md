# Yaş Kapısı ve Yasal Kabul API'si

Base URL: `/api/v1`

## Güncel belgeler

```json
[
  {
    "documentKey": "TERMS_OF_SERVICE",
    "version": "2026-10-10",
    "url": "https://example.com/terms",
    "locale": "tr-TR",
    "effectiveAt": "2026-10-10"
  },
  {
    "documentKey": "COMMUNITY_GUIDELINES",
    "version": "2026-10-10",
    "url": "https://example.com/community-guidelines",
    "locale": "tr-TR",
    "effectiveAt": "2026-10-10"
  }
]
```

`GET /auth/legal-documents/current` public endpoint'idir; mevcut Gateway auth route'u üzerinden çalışır. İstemci kayıt/onboarding ekranında belge bağlantılarını ve sürümlerini bu yanıttan almalıdır. Belgeler yayımlanana kadar `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=false` modunda endpoint metadata yoksa `200 OK` ve boş liste döndürür.

Örnek metadata içindeki example.com ve sürüm değerleri yalnızca şema örneğidir; gerçek değerler Config Server'dan alınmalıdır. URL, sürüm, locale veya yürürlük tarihi yapılandırılmamış ya da geçersizse `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=true` olduğunda endpoint `LEGAL_DOCUMENTS_UNAVAILABLE` (361, 503) döndürür. Zorunluluk kapalıyken boş liste döner. Backend remote URL'yi açıp hukuk metnini doğrulamaz; yapılandırılmış HTTPS URL'sinin biçimini ve metadata'yı doğrular. Bu nedenle örnek URL'ler gerçek belge yerine kullanılamaz.

Config Server'daki `LEGAL_TERMS_VERSION`, `LEGAL_TERMS_URL`, `LEGAL_TERMS_EFFECTIVE_AT`, `LEGAL_GUIDELINES_VERSION`, `LEGAL_GUIDELINES_URL` ve `LEGAL_GUIDELINES_EFFECTIVE_AT` değişkenlerinin varsayılanı boştur. `LEGAL_DOCUMENTS_LOCALE` varsayılanı `tr-TR`'dir. `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE` varsayılanı `false`'tur; böylece sözleşmeler yayımlanmadan parola kaydı ve yeni OAuth onboarding kabul olmadan tamamlanabilir. Kabul gönderilmez veya doğrulanamazsa kabul kaydı yazılmaz. Geçerli güncel kabul gönderilirse kayıt edilir. Gerçek belgeler yayımlandığında bu değişkeni `true` yaparak zorunluluk açılır; sürümler, URL'ler, locale ve yürürlük tarihleri yayımlanmış belgelerle eşleştirilmelidir.

### Belgeler yayımlanmamışken auth etkisi

| Akış | `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=false` | `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=true` |
|---|---|---|
| `GET /auth/legal-documents/current` | Metadata yoksa `200 OK` ve boş liste | Metadata yoksa 361/503 |
| Parola ile yeni kayıt | Kabul olmadan devam eder; kabul kaydı oluşturulmaz. Geçerli güncel kabul gönderilirse kaydedilir. | İki güncel belgenin açık kabulü zorunlu |
| Yeni OAuth hesabı onboarding'i | Kabul olmadan tamamlanır; kabul kaydı oluşturulmaz. Geçerli güncel kabul gönderilirse kaydedilir. | İki güncel belgenin açık kabulü zorunlu |
| Mevcut parola/OAuth hesabıyla sign-in ve refresh | Legal kabul aranmaz; hesap, parola/provider ve yaş kontrolleri uygulanır. | Aynı |
| Legal kabul durumunu okuma | Metadata yoksa boş liste | Metadata yoksa 361/503 |
| Mevcut hesap için legal kabul yazma | Güncel belgeler ve tam kabul payload'ı yine gerekir | Aynı |

Şu an zorunluluk kapalıdır; yeni hesap akışları sözleşme kabulüne takılmaz. İleride metinler hazır olduğunda Config Server'da `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=true` ayarlanmalıdır.

## Kayıt ve OAuth onboarding

### Yeni parola hesabı: client akışı

1. Kullanıcı kayıt ekranını açtığında, auth gerektirmeyen `GET /auth/legal-documents/current` çağrısını yapın.
2. Yanıt boş listeyse belge gösterimi ve kabul kaydı olmadan kayıt akışına devam edin. Belgeler dönüyorsa bağlantıları ve metadata'yı gösterin.
3. `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=false` iken kabul kutuları kayıt için zorunlu değildir. Kullanıcı açıkça kabul ederse seçimleri isteğe ekleyin; kabul edilmediyse `legalAcceptance` alanını göndermeyin.
4. Kayıt isteğinde profil, doğum tarihi, email ve parola alanlarını gönderin. Geçerli güncel bir kabul payload'ı gönderilmişse aynı `POST /auth/register` işleminde kaydedilir. `POST /user/me/legal-acceptances` bu aşamada kullanılmaz; o endpoint oturum açmış mevcut hesaplar içindir.
5. `202 Accepted` ve boş body alındığında email aktivasyon ekranına geçin. Aktivasyon tamamlandıktan sonra kullanıcı `POST /auth/authenticate` ile giriş yapar.

`GET /auth/legal-documents/current` zorunluluk açıkken `361 LEGAL_DOCUMENTS_UNAVAILABLE` dönerse client örnek ya da hardcoded belge değeri kullanmamalı ve kayıt akışını durdurmalıdır. Zorunluluk kapalıyken metadata yokluğu boş listeyle belirtilir ve parola kaydı devam edebilir.

### OAuth ile yeni hesap: client akışı

OAuth `POST /auth/oauth/sign-in` isteğinden `200` ve uygulama token'ları dönerse bu mevcut hesaptır; sign-in sırasında legal kabul aranmaz. `ACCOUNT_PENDING_ONBOARDING` (`code`, numeric `businessErrorCode: 308`) dönerse henüz kullanıcı/oturum oluşturulmamıştır. Client onboarding profil alanlarını toplar. Belgeler varsa gösterilebilir; `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE=false` iken kabul isteğe bağlıdır. Sonra geçerli provider kanıtı ve varsa geçerli `legalAcceptance` ile `POST /auth/oauth/onboarding` çağrılır. Başarılı onboarding token döndürür.

Zorunluluk kapalıyken metadata yoksa onboarding devam eder ve legal kabul kaydı oluşturulmaz. Zorunluluk açıkken metadata alınamazsa `361` döner ve onboarding tamamlanmaz. Var olan ve önceden bağlanmış OAuth hesabının sign-in'i bu metadata hatasından etkilenmez.

### Kabul isteği ve hata sonrası davranış

Yeni hesap kaydında da OAuth onboarding'de de aşağıdaki payload aynı isteğin parçasıdır; kabul için önceden ayrı bir authenticated çağrı yapılmaz:

Zorunluluk açıkken `POST /auth/register` ve yeni OAuth hesabı için `POST /auth/oauth/onboarding` gövdeleri `legalAcceptance` alanı içermelidir. Zorunluluk kapalıyken bu alan isteğe bağlıdır:

```json
{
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

İstemci `documents` listesine yalnızca kullanıcının açıkça kabul ettiği belgeleri koymalıdır. Sunucu her belge için sürüm ve locale değerlerini Config Server'daki güncel değerle karşılaştırır. Zorunluluk açıkken güncel olmayan veya farklı locale kullanan istek 362/409; eksik belge 363/428 döndürür. Zorunluluk kapalıyken eksik, eski veya doğrulanamayan kabul kayıt oluşturmaz ve hesap kaydını durdurmaz. Kullanıcı, profil, OAuth identity, geçerli kabul kayıtları, outbox ve ilk token'lar aynı veritabanı transaction'ında oluşturulur.

| Yanıt | Client davranışı |
|---|---|
| `362 LEGAL_DOCUMENT_VERSION_MISMATCH` | Zorunluluk açıkken metadata'yı yeniden alın ve güncel belgeyi kullanıcıya gösterin. Zorunluluk kapalıyken kabul kaydı olmadan kayıt devam eder. |
| `363 LEGAL_ACCEPTANCE_REQUIRED` | Zorunluluk açıkken eksik belgeyi kullanıcıya açıkça kabul ettirin. Zorunluluk kapalıyken kabul isteğe bağlıdır. |
| `361 LEGAL_DOCUMENTS_UNAVAILABLE` | Zorunluluk açıkken kayıt/onboarding'i durdurun; örnek metadata kullanmayın. Zorunluluk kapalıyken güncel belgeler endpoint'i boş liste döndürür. |
| `360 AGE_REQUIREMENT_NOT_MET` | Akışı sonlandırın; doğum tarihini client'ta değiştirmeye veya kayıt isteğini tekrar etmeye yönlendirmeyin. |

Belge seçimi, versiyon ve locale hata dalları için client `code` alanını kullanmalıdır; numeric code servis bağlamındaki ek referanstır. Ortak hata sözleşmesi için [01-error-codes.md](01-error-codes.md) dosyasına bakın.

Kayıt ve OAuth onboarding doğum tarihini de 18+ kontrolünden geçirir. 18 yaşını doldurmayan veya doğum tarihi bulunmayan hesap için `AGE_REQUIREMENT_NOT_MET` (360, 403) döner. Kontrol kullanıcı/identity/profil/kabul/token/outbox kayıtları ve e-posta yan etkilerinden önce yapılır.

## Mevcut hesapların kabul durumu

`GET /user/me/legal-acceptances` authenticated endpoint'i her iki güncel belge için `accepted`, `acceptedAt` ve güncel belge metaverisini döndürür. Kullanıcı sürümü daha önce kabul etmediyse `accepted: false`, `acceptedAt: null` gelir.

Örnek yanıt:

```json
[
  {
    "documentKey": "TERMS_OF_SERVICE",
    "version": "2026-10-10",
    "url": "https://example.com/terms",
    "locale": "tr-TR",
    "effectiveAt": "2026-10-10",
    "accepted": false,
    "acceptedAt": null
  },
  {
    "documentKey": "COMMUNITY_GUIDELINES",
    "version": "2026-10-10",
    "url": "https://example.com/community-guidelines",
    "locale": "tr-TR",
    "effectiveAt": "2026-10-10",
    "accepted": true,
    "acceptedAt": "2026-10-10T08:30:00Z"
  }
]
```

`POST /user/me/legal-acceptances` authenticated endpoint'i aynı `legalAcceptance` gövdesini alır ve `204 No Content` döndürür. Aynı belge sürümü ve locale tekrar gönderilirse işlem idempotenttir; yeni bir sürüm için yeni kabul satırı eklenir.

Mevcut hesap için client sırası: access token aldıktan sonra `GET /user/me/legal-acceptances` çağırın; güncel sürümlerden biri `accepted: false` ise kullanıcıya belge ve kabul ekranını gösterin; iki belge de açıkça kabul edildiğinde `POST /user/me/legal-acceptances` ile ikisini birlikte gönderin. `204` sonrasında status'u yeniden okuyup UGC client kapısını güncelleyin. Bu ekran login'i veya salt-okuma akışlarını kapatmak zorunda değildir.

`GET /user/me/legal-acceptances` `361` döndürürse client kabul durumunu tahmin etmemeli veya daha önceki sürümü güncelmiş gibi göstermemelidir. Sign-in ve refresh legal metadata nedeniyle reddedilmez; ancak bu sürümde yeni UGC yazımlarını açmak için güncel kabul doğrulanamadığından belge/UGC ekranında sunucu yapılandırma sorununu göstermelidir.

## Oturum yaşı kontrolü

Parola/OAuth login ve refresh, kayıtlı doğum tarihinin 18+ şartını karşılamasını kontrol eder. Şart karşılanmazsa `AGE_REQUIREMENT_NOT_MET` (360, 403) döner ve yeni token üretilmez. Yeni uygulama yayını öncesinde eski kullanıcı oturumlarını boşaltma adımı yoktur.

Yaş eşiği UTC takvim tarihine göre hesaplanır; 29 Şubat doğumlu kullanıcı artık yıllarda 28 Şubat'ta 18 yaşını doldurmuş sayılır. `PUT /user/me` doğum tarihinin 18+ şartını karşılamasını ister. `PATCH /user/me` içinde `birthDate` gönderilmişse aynı kontrol yapılır; reddedilen güncelleme kaydedilmez. Bu kontroller mevcut hesapları otomatik silmez.

## İstemci UGC akışı ve sınır

Mobil istemci uygulama açılışında kabul durumunu sorgulamalı; güncel kabul eksikse Terms/Guidelines ekranını açmalı ve kabul tamamlanana kadar içerik oluşturma/düzenleme eylemlerini kapatmalıdır. Okuma, raporlama, kendi içeriğini silme ve hesap silme akışları açık kalmalıdır.

Bu API kabul kayıtlarını user-service'te tutar. JWT claim'i, Gateway header/filter değişikliği veya debate-service/file-service yazım endpoint'lerinde sunucu tarafı kabul denetimi eklemez. Bu sürümde doğrudan API çağrısına karşı UGC enforcement mobil istemci sınırındadır.

Legal kabulü her authenticated istekte kontrol eden merkezi backend gate yoktur. Mevcut hesapla sign-in veya token refresh sırasında da güncel legal acceptance zorunlu tutulmaz. Mobil istemci, metadata erişilebilir olduğunda sign-in sonrası kabul durumunu sorgulayıp eksik/güncel olmayan kabul için UGC istemci kapısını uygulamalıdır.
