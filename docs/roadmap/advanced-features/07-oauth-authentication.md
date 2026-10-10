# OAuth: Uygulama Durumu ve Yapılacaklar

- **Güncelleme:** 10.10.2026
- **Kapsam:** Android Google; iOS Google ve Apple. Web OAuth bu ürün kapsamına dahil değildir.

## Mevcut durum

- [x] Backend OAuth sign-in/onboarding endpoint'leri, Google/Apple provider token doğrulaması, OAuth identity ve hesap silme/revoke iş akışı mevcut.
- [x] user-service migration'larında OAuth identity V6, provider revoke işleri V7 olarak yer alıyor.
- [x] OAuth unit ve integration test kaynakları mevcut. Bu doküman güncel test çalıştırmasının başarılı olduğunu iddia etmez.
- [ ] Google/Apple portal ayarları, Coolify secret aktarımı, mobil istemci entegrasyonu ve gerçek cihaz E2E bu kod görünümünden doğrulanmış değildir.
- [x] OAuth onboarding ve sign-in mevcut user-service 18+ kontrolüne bağlandı; onboarding güncel belge kabulünü aynı transaction içinde kaydediyor. UGC ekran kapısı ve kapsam sınırı [08-age-gate-and-legal-acceptance.md](08-age-gate-and-legal-acceptance.md) içindedir. JWT/Gateway değişikliği bu planın parçası değildir.

## Yapılacaklar

### Sağlayıcı ve mobil yapılandırması

- [ ] Android Google kaydında package name ile debug, release ve Play App Signing SHA-1 değerlerini doğrula.
- [ ] iOS Google kaydında gerçek bundle ID ve reversed client ID URL scheme değerlerini doğrula.
- [ ] İki native Google istemcisinde backend audience olarak aynı Google Web client ID'yi serverClientId kullan. Bu client yalnız native token audience'ı içindir; web sign-in, origin veya callback yapılandırma.
- [ ] Apple Developer hesabında gerçek iOS App ID ve Sign in with Apple capability'yi doğrula. App ID/bundle ID'yi backend audience ayarıyla eşleştir.
- [ ] Apple Team ID ve Key ID'yi kaydet; .p8 private key'i ve Apple revoke-token şifreleme anahtarını Coolify/secret store üzerinden user-service container'ına aktar. Secret'ları Git'e, Config Server YAML'a veya image'a yazma.
- [ ] Resend gönderici domain'ini Apple Private Email Relay'e ekle; SPF/DKIM ve relay teslimatını doğrula.
- [ ] Apple Services ID, browser callback veya Apple server-to-server notification endpoint'i MVP için gerekli değildir. Sağlayıcı iznini hesap silme akışında revoke etme mevcut tasarımda yeterlidir.

### Mevcut backend akışını ortamda doğrula

- [ ] Android ve iOS'tan alınan Google ID token'larının yalnız yapılandırılmış server audience ile kabul edildiğini; Apple token'ının yalnız iOS App ID audience'iyle kabul edildiğini doğrula.
- [ ] İmza/JWKS, issuer, audience, expiry, subject, e-posta doğrulaması ve nonce kontrollerini; Apple authorization code exchange ve tek kullanımlık code davranışını gerçek sağlayıcı credential'larıyla dene.
- [ ] Onboarding tamamlanmadan user/identity yaratılmadığını; tamamlanınca mevcut user/profile/identity/outbox/session işlemlerinin korunduğunu doğrula.
- [ ] Hesap silmede provider yeniden doğrulamasını, yerel silmenin provider revoke hatasıyla durmamasını ve revoke job'ın tekrar deneme/temizleme davranışını doğrula.
- [ ] OAuth-only hesapta parola, email-change, deactivate/reactivate ve mevcut password hesabı akışlarının sözleşmelerini regression test et.
- [ ] Coolify'da OAuth secret'larının Compose interpolation ile user-service process environment'ına geçtiğini ve loglarda görünmediğini doğrula.

### Mobil yayın ve doğrulama

- [ ] Android Google, iOS Google ve iOS Apple giriş/onboarding ekranlarını mevcut API sözleşmeleriyle eşleştir; provider ID token'ını uygulama token'ı gibi saklama veya gönderme.
- [ ] OAuth onboarding'de gösterilen yasal belge sürümlerinin API'ye gönderilen sürümlerle aynı olduğunu ve eski istemci hata akışının reaccept ekranına gittiğini doğrula.
- [x] user-service unit ve integration paketleri scripts/dev.sh üzerinden çalıştırıldı: 268 unit ve 87 integration testi geçti. Gerçek Android/iOS cihazlarında yeni kullanıcı, mevcut kullanıcı ve hesap silme akışları ayrıca doğrulanmalıdır.
- [ ] Production release öncesi provider secret'larının user-service'e ulaştığını, mobil sürüm ve user-service config'inin uyumlu olduğunu doğrula.

## Korunacak kararlar

- Kanonik kullanıcı user-service users kaydıdır; OAuth identity anahtarı e-posta değil (provider, subject) çiftidir.
- E-posta eşleşmesi hesap bağlama yetkisi vermez. Otomatik/explicit linking ve hesap birleştirme yoktur.
- Mevcut e-posta/parola kayıt ve giriş akışları korunur; OAuth bu yaşam döngüsüne eklenir.
- Google provider access/refresh token'ları saklanmaz. Apple revoke için gereken token yalnız şifrelenmiş biçimde user-service akışında tutulur.
- Hesap silme yerel user/identity/session verisini ve mevcut USER_DELETED event sözleşmesini korur. Provider revoke başarısızlığı yerel silmeyi geri almaz.
- Deactivate/reactivate mevcut event davranışıyla çalışır; dondurma provider iznini revoke etmez.
- Google Web client yalnız native serverClientId/backend audience değeridir. Web OAuth bu planın dışındadır.

## İlgili belgeler ve kod

- [OAuth mobil istemci sözleşmesi](../../api-docs/02-oauth-mobile-client-integration.md)
- [Authentication API](../../api-docs/01-authentication.md)
- [API hata kodları](../../api-docs/08-error-codes.md)
- [18+ ve UGC öncesi yasal kabul planı](08-age-gate-and-legal-acceptance.md)
- [OAuth controller](../../../user-service/src/main/java/com/founder/userservice/controller/oauth/OAuthAuthenticationController.java)
- [OAuth config-server ayarları](../../../config-server/src/main/resources/configs/user-service.yml)
- [Compose servis tanımı](../../../docker-compose.yaml)
