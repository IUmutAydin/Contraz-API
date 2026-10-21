# Contraz-API İstemci API Rehberi

Bu klasör mobil/web istemcilerin Gateway üzerinden çağırdığı API sözleşmelerini ve ürün akışlarını açıklar. Endpoint davranışları gerçek servis koduna göre belgelenmiştir; iş kurallarında servis kodu ve OpenAPI kataloğu source of truth'tur.

## Başlamadan önce

- Her ortam için uygulamanın Gateway base URL'sini kullanın. Aşağıdaki path'ler `/api/v1` altındaki Gateway path'leridir; servis portlarına doğrudan bağlanmayın.
- Oturum gerektiren çağrılara `Authorization: Bearer <accessToken>` ekleyin. Refresh token yalnızca refresh/logout sözleşmelerinde gönderilir; access token yerine kullanılmaz.
- Kayıt, OAuth, belge kabulü, istek/yanıt gövdeleri ve başarı durumları ilgili konu dosyalarında tanımlıdır. `204 No Content` yanıtlarında body beklemeyin; `202 Accepted` bir isteğin kabul edildiğini belirtir, daha sonra tamamlanabilecek e-posta/report işleminin anında tamamlandığını değil.
- Client dallanmalarını hata `code` alanına göre yapın. Servise özel `businessErrorCode` destek ve log korelasyonu için yararlıdır; ortak hata biçimi ve client davranışı [01-error-codes.md](01-error-codes.md) içindedir.
- Mobil OAuth bu sürümde Android Google ve iOS Google/Apple içindir. Web OAuth desteklenmez.

## İstemci için temel akışlar

### Yeni parola hesabı

```text
GET /auth/legal-documents/current (oturumsuz)
  → config zorunlu kılıyorsa belgeleri göster ve açık kabul al; değilse kabul isteğe bağlıdır
POST /auth/register (profil + doğum tarihi + parola + varsa legal kabul)
  → 202 Accepted
e-postadaki bağlantı ile hesabı etkinleştir
POST /auth/authenticate
  → access token + refresh token
```

Yeni hesap için önceden kullanıcı veya oturum gerekmez. Belge metadata'sının kayıt için zorunlu olup olmadığı `LEGAL_DOCUMENTS_REQUIRE_ACCEPTANCE` ayarına bağlıdır. Ayar `false` iken metadata yoksa endpoint boş liste döner ve parola kaydı kabul olmadan tamamlanabilir; `true` iken güncel belgeler ve açık kabul gerekir. Ayrıntılar [04-legal-acceptance.md](04-legal-acceptance.md) ve [02-authentication.md](02-authentication.md) içindedir.

### Mobil OAuth hesabı

```text
Native provider sign-in
POST /auth/oauth/sign-in
  ├─ 200: mevcut hesap, uygulama token'larını sakla
  └─ 409 / ACCOUNT_PENDING_ONBOARDING: profil ekranını aç; belge gösterimi ve kabul config'e bağlı
       POST /auth/oauth/onboarding
         → 200: yeni hesap ve uygulama token'ları (legal kabul config'e bağlı)
```

OAuth SDK ayarları, nonce, hata yönlendirmesi ve silme kanıtı için [03-oauth-mobile-client-integration.md](03-oauth-mobile-client-integration.md) dosyasını izleyin. Onboarding sırasında legal kabul gerekiyorsa aynı istekte gönderilir; zorunluluk ve metadata davranışı [04-legal-acceptance.md](04-legal-acceptance.md) içinde açıklanır.

### Oturumlu çağrılar ve gerçek zamanlı güncellemeler

Authenticated REST çağrılarında access JWT kullanılır. Debate WebSocket'inde client yalnızca subscribe eder; yazma işlemlerini REST ile yapar. Notification WebSocket'i kişisel bildirimleri iletir; REST inbox bağlantı olmasa da kullanılabilir. Bağlantı, event ve reconnect sözleşmeleri [10-websocket.md](10-websocket.md), [11-presence.md](11-presence.md) ve [12-client-social-and-notifications.md](12-client-social-and-notifications.md) içindedir.

## Servis ve konu haritası

| Konu | Gateway path örneği | Servis | Rehber |
|---|---|---|---|
| Ortak hata sözleşmesi | Tüm API'ler | Tümü | [01-error-codes.md](01-error-codes.md) |
| Auth ve hesap/profil | `/auth/*`, `/user/me/*`, `/users/*` | user-service | [02-authentication.md](02-authentication.md) |
| Mobil OAuth | `/auth/oauth/*` | user-service | [03-oauth-mobile-client-integration.md](03-oauth-mobile-client-integration.md) |
| Yaş ve yasal kabul | `/auth/legal-documents/current`, `/user/me/legal-acceptances` | user-service | [04-legal-acceptance.md](04-legal-acceptance.md) |
| Club ve membership | `/clubs/*` | user-service | [05-clubs.md](05-clubs.md) |
| Debate CRUD, session ve voice | `/debates/*` | debate-service | [06-debate-lifecycle.md](06-debate-lifecycle.md) |
| Debate katılımcıları | `/debates/{id}/participants*` | debate-service | [07-participant-flow.md](07-participant-flow.md) |
| Chat, argument, reaction ve vote | `/debates/{id}/chat*`, `/argument*`, `/vote*` | debate-service | [08-interactions.md](08-interactions.md) |
| Profil resmi ve Club banner | `/files/*` | file-service | [09-file-upload.md](09-file-upload.md) |
| Debate ve notification WebSocket | `/ws/debate`, `/ws/notifications` | debate-service, notification-service | [10-websocket.md](10-websocket.md), [12-client-social-and-notifications.md](12-client-social-and-notifications.md) |
| Online/offline presence | `/presence/*` | debate-service | [11-presence.md](11-presence.md) |
| Social graph ve notification inbox | `/users/*`, `/user/me/*`, `/notifications/*` | user-service, notification-service | [12-client-social-and-notifications.md](12-client-social-and-notifications.md) |
| Report ve admin moderation | `/admin/moderation/*`, `*/reports` | user-service, debate-service | [13-moderation-and-reporting.md](13-moderation-and-reporting.md) |
| İş kuralları hızlı kontrolü | — | Birden çok servis | [14-business-rules.md](14-business-rules.md) |

## Özelliğe göre okuma sırası

| Client işi | Önce okunacak rehberler |
|---|---|
| Hata yakalama ve kullanıcıya gösterme | 01 Hata sözleşmesi, ardından ilgili feature rehberi |
| Parola ile kayıt/giriş, token ve profil | 02 Auth → 04 Yasal kabul |
| Google/Apple login ve yeni OAuth hesabı | 02 Auth → 03 Mobil OAuth → 04 Yasal kabul |
| Club oluşturma/üyelik ve Club debate | 05 Club → 06 Debate → 07 Katılımcı |
| Debate ekranı ve canlı oturum | 06 Debate → 07 Katılımcı → 08 Etkileşim → 10 WebSocket |
| Mesaj, argument, reaction ve oy | 08 Etkileşim → 10 WebSocket |
| Profil resmi veya banner | 09 Dosya yükleme; Club banner için 05 Club |
| Social ilişkiler ve bildirimler | 12 Social/notifications → 10 WebSocket |
| Moderation ekranı veya report gönderme | 13 Moderation → 01 Hata sözleşmesi |

## Servis sınırları

Client bütün senkron istekleri Gateway'e gönderir. Kafka, outbox, projection ve servisler arası event akışları backend uygulama ayrıntılarıdır; client bunları başlatmaz ve senkron tamamlanma sinyali olarak kullanmaz. İlgili endpoint'in döndürdüğü HTTP status/response client sözleşmesidir.

Servis bazlı güncel endpoint/model kataloğu için projenin OpenAPI/Swagger çıktısı, bu rehberdeki iş akışları için ilgili konu dosyası kullanılmalıdır. Rehberdeki örnekler şema örneğidir; kişisel veri, token veya provider kanıtlarını loglamayın.
