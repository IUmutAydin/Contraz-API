# 14 — Yaş Kapısı ve Yasal Kabul API'si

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

Örnek metadata içindeki example.com ve sürüm değerleri yalnızca şema örneğidir; gerçek değerler Config Server'dan alınmalıdır. Değerler Config Server'dan gelir. URL, sürüm veya yürürlük tarihi yapılandırılmamışsa endpoint `LEGAL_DOCUMENTS_UNAVAILABLE` (361, 503) döndürür; kayıt da aynı nedenle tamamlanmaz. Yayın öncesi şu değerler sağlanmalıdır: `LEGAL_TERMS_VERSION`, `LEGAL_TERMS_URL`, `LEGAL_TERMS_EFFECTIVE_AT`, `LEGAL_GUIDELINES_VERSION`, `LEGAL_GUIDELINES_URL`, `LEGAL_GUIDELINES_EFFECTIVE_AT`. `LEGAL_DOCUMENTS_LOCALE` varsayılanı `tr-TR`'dir. Linkler kalıcı HTTPS adresi olmalıdır.

## Kayıt ve OAuth onboarding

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

## Oturum yaşı kontrolü

Parola/OAuth login ve refresh, kayıtlı doğum tarihinin 18+ şartını karşılamasını kontrol eder. Şart karşılanmazsa `AGE_REQUIREMENT_NOT_MET` (360, 403) döner ve yeni token üretilmez. Yeni uygulama yayını öncesinde eski kullanıcı oturumlarını boşaltma adımı yoktur.

Yaş eşiği UTC takvim tarihine göre hesaplanır; 29 Şubat doğumlu kullanıcı artık yıllarda 28 Şubat'ta 18 yaşını doldurmuş sayılır. `PUT /user/me` doğum tarihinin 18+ şartını karşılamasını ister. `PATCH /user/me` içinde `birthDate` gönderilmişse aynı kontrol yapılır; reddedilen güncelleme kaydedilmez. Bu kontroller mevcut hesapları otomatik silmez.

## İstemci UGC akışı ve sınır

Mobil istemci uygulama açılışında kabul durumunu sorgulamalı; güncel kabul eksikse Terms/Guidelines ekranını açmalı ve kabul tamamlanana kadar içerik oluşturma/düzenleme eylemlerini kapatmalıdır. Okuma, raporlama, kendi içeriğini silme ve hesap silme akışları açık kalmalıdır.

Bu API kabul kayıtlarını user-service'te tutar. JWT claim'i, Gateway header/filter değişikliği veya debate-service/file-service yazım endpoint'lerinde sunucu tarafı kabul denetimi eklemez. Bu sürümde doğrudan API çağrısına karşı UGC enforcement mobil istemci sınırındadır.
