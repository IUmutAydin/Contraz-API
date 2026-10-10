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

`GET /auth/legal-documents/current` public endpoint'idir; mevcut Gateway auth route'u üzerinden çalışır. İstemci kayıt/onboarding ekranında belge bağlantılarını ve sürümlerini bu yanıttan almalıdır.

Örnek metadata içindeki example.com ve sürüm değerleri yalnızca şema örneğidir; gerçek değerler Config Server'dan alınmalıdır. URL, sürüm, locale veya yürürlük tarihi yapılandırılmamış ya da geçersizse endpoint `LEGAL_DOCUMENTS_UNAVAILABLE` (361, 503) döndürür. Backend remote URL'yi açıp hukuk metnini doğrulamaz; yapılandırılmış HTTPS URL'sinin biçimini ve metadata'yı doğrular. Bu nedenle örnek URL'ler gerçek belge yerine kullanılamaz.

Config Server'daki `LEGAL_TERMS_VERSION`, `LEGAL_TERMS_URL`, `LEGAL_TERMS_EFFECTIVE_AT`, `LEGAL_GUIDELINES_VERSION`, `LEGAL_GUIDELINES_URL` ve `LEGAL_GUIDELINES_EFFECTIVE_AT` değişkenlerinin varsayılanı boştur. `LEGAL_DOCUMENTS_LOCALE` varsayılanı `tr-TR`'dir. Gerçek metinler ve kalıcı HTTPS adresleri yayımlanana kadar belge metadata'sı tamamlanmış sayılmaz; bu durumda mevcut belge endpoint'i 361/503 verir ve yeni hesap kabulü tamamlanamaz. Yayına çıkmadan önce sürümler, URL'ler, locale ve yürürlük tarihleri gerçek yayımlanmış belgelerle eşleştirilmelidir.

### Belgeler yayımlanmamışken auth etkisi

| Akış | Güncel legal metadata gerekir mi? | Metadata yoksa davranış |
|---|---|---|
| `GET /auth/legal-documents/current` | Evet | `LEGAL_DOCUMENTS_UNAVAILABLE` (361, 503) |
| Parola ile yeni kayıt | Evet | Güncel kabul doğrulanamadığı için hesap oluşturulamaz. Eksik kabul gövdesi 363/428; geçerli şekilli kabul ile metadata yüklenememesi 361/503 üretir. |
| Yeni OAuth hesabı onboarding'i | Evet | OAuth sign-in yeni identity için 308 `ACCOUNT_PENDING_ONBOARDING` döndürür; onboarding tamamlanamaz ve hesap/token oluşturulmaz. |
| Mevcut parola hesabının sign-in'i | Hayır | Legal kabul kontrolü çalışmaz; parola, hesap durumu ve yaş kontrolleri yine uygulanır. |
| Önceden bağlı OAuth identity ile sign-in | Hayır | Legal kabul kontrolü çalışmaz; provider doğrulaması, hesap durumu ve yaş kontrolleri yine uygulanır. |
| Refresh token | Hayır | Legal kabul kontrolü çalışmaz; refresh ve yaş/hesap kontrolleri uygulanır. |
| Mevcut legal acceptance durumunu okuma veya kabul etme | Evet | Durum sorgusu ve güncel, tam kabul payload'ı 361/503 alır. Eksik kabul payload'ı 363/428 alır. Metadata olmadan kabul kaydı başarıyla yazılamaz. |

Dolayısıyla belgeler henüz yoksa yeni parola kaydı ve yeni OAuth onboarding için gerçek bir ürün engeli vardır. Mevcut kullanıcıların sign-in ve refresh'i legal metadata nedeniyle kesilmez. Config Server'ın deploy ortamındaki çözülmüş değerleri ayrıca kontrol edilmelidir; repository'deki boş fallback, tek başına canlı ortamın değerlerini kanıtlamaz.

## Kayıt ve OAuth onboarding

### Yeni parola hesabı: client akışı

1. Kullanıcı kayıt ekranını açtığında, auth gerektirmeyen `GET /auth/legal-documents/current` çağrısını yapın.
2. Her belge için yanıtın `url`, `version`, `locale` ve `effectiveAt` değerlerini gösterin. URL'leri kullanıcıya açılabilir bağlantı olarak sunun; metadata içindeki değerleri yerel olarak güncel sürüm kabul edin.
3. İki onay kutusunu da başlangıçta işaretsiz gösterin. Kullanıcı her iki belgeyi açıkça kabul etmeden kayıt butonunu etkinleştirmeyin. Seçimleri yalnızca formun geçici durumunda tutun; kabulü yeni hesap adına önceden yazacak authenticated endpoint yoktur.
4. Kullanıcı kayıt gönderdiğinde profil, doğum tarihi, email, parola ve kabul edilen iki belgenin `documentKey`, `version`, `locale` değerlerini tek `POST /auth/register` isteğinde gönderin. `POST /user/me/legal-acceptances` bu aşamada kullanılmaz; o endpoint oturum açmış mevcut hesaplar içindir.
5. `202 Accepted` ve boş body alındığında email aktivasyon ekranına geçin. Aktivasyon tamamlandıktan sonra kullanıcı `POST /auth/authenticate` ile giriş yapar.

`GET /auth/legal-documents/current` `361 LEGAL_DOCUMENTS_UNAVAILABLE` dönerse client örnek ya da hardcoded belge değeri kullanarak kayıt denememelidir. Kayıt ekranında belge yüklenemediğini belirtip yeniden denemeyi sunun; metadata sunucu tarafında hazır olana kadar yeni parola hesabı oluşturulamaz.

### OAuth ile yeni hesap: client akışı

OAuth `POST /auth/oauth/sign-in` isteğinden `200` ve uygulama token'ları dönerse bu mevcut hesaptır; sign-in sırasında legal kabul aranmaz. `ACCOUNT_PENDING_ONBOARDING` (`code`, numeric `businessErrorCode: 308`) dönerse henüz kullanıcı/oturum oluşturulmamıştır. Client güncel belgeleri alıp açık kabul ve onboarding profil alanlarını toplar, sonra geçerli provider kanıtı ve `legalAcceptance` ile `POST /auth/oauth/onboarding` çağırır. Başarılı onboarding token döndürür.

Yeni OAuth onboarding için metadata alınamıyorsa `361` ile onboarding durdurulur. Bu yanıt yeni identity için kalıcı pending hesap veya uygulama token'ı oluşturmaz; metadata hazır olduktan sonra provider sign-in akışı yeniden başlatılmalıdır. Var olan ve önceden bağlanmış OAuth hesabının sign-in'i bu metadata hatasından etkilenmez.

### Kabul isteği ve hata sonrası davranış

Yeni hesap kaydında da OAuth onboarding'de de aşağıdaki payload aynı isteğin parçasıdır; kabul için önceden ayrı bir authenticated çağrı yapılmaz:

`POST /auth/register` ve yeni OAuth hesabı için `POST /auth/oauth/onboarding` gövdeleri `legalAcceptance` alanı içermelidir:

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

İstemci `documents` listesine yalnızca kullanıcının açıkça kabul ettiği iki güncel belgeyi koymalıdır. Sunucu her belge için sürüm ve locale değerlerini Config Server'daki güncel değerle karşılaştırır. Güncel olmayan veya farklı locale kullanan istek `LEGAL_DOCUMENT_VERSION_MISMATCH` (362, 409); eksik belge `LEGAL_ACCEPTANCE_REQUIRED` (363, 428) döndürür. Kullanıcı, profil, OAuth identity, kabul kayıtları, outbox ve ilk token'lar aynı veritabanı transaction'ında oluşturulur.

| Yanıt | Client davranışı |
|---|---|
| `362 LEGAL_DOCUMENT_VERSION_MISMATCH` | Belge listesini yeniden alın; yeni sürüm/linkleri kullanıcıya gösterin ve her iki açık kabulü tekrar alın. Eski payload'ı otomatik tekrar göndermeyin. |
| `363 LEGAL_ACCEPTANCE_REQUIRED` | Eksik belge onayını işaretleyin; kullanıcıya ilgili belgeyi açıp açıkça kabul etme olanağı verin. |
| `361 LEGAL_DOCUMENTS_UNAVAILABLE` | Kayıt/onboarding'i durdurun; örnek veya önbellekteki metadata ile kabul varmış gibi davranmayın. |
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
