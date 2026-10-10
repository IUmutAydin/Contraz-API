# 08 — 18+ Yaş Kapısı ve UGC Öncesi Yasal Kabul

- **Karar:** Asgari yaş 18; ürün kararı kesindir.
- **Durum:** User-service backend işleri `main` branch'ine alındı; mobil istemci kapısı ve gerçek cihaz doğrulaması bekliyor.
- **Legal belge yayın durumu:** Terms of Service ve Community Guidelines henüz yayımlanmadı. Config Server YAML'daki altı legal metadata değişkeninin fallback değeri boştur. Gerçek belgeler ve metadata hazırlanana kadar yeni parola kaydı ve yeni OAuth onboarding 361 `LEGAL_DOCUMENTS_UNAVAILABLE` ile tamamlanamaz; mevcut kullanıcı sign-in/refresh akışı legal kabul nedeniyle bloklanmaz. Deploy ortamındaki çözülmüş Config Server değerleri ayrıca doğrulanmalıdır.
- **Etkilenen girişler:** E-posta/parola ve Android Google, iOS Google/Apple. Web OAuth bu belgenin kapsamına girmez.
- **OAuth bağlantısı:** Sağlayıcı işleri [07-oauth-authentication.md](07-oauth-authentication.md) içinde izlenir.

## Uygulama yaklaşımı

Kapsamı mevcut user-service kayıt ve OAuth akışlarına kabul/yaş doğrulaması eklemek ve mobil istemcide UGC öncesi zorunlu ekranı uygulamakla sınırlı tut. Backend işi JWT claim'leri, Gateway header/filter sözleşmesi ve debate/file servislerinin yetkilendirmesi değiştirilmeden tamamlandı.

Bu sınırın sonucu açık olmalı: mobil uygulama UGC yazımını kabul verilene kadar engeller; debate-service ve file-service doğrudan API çağrısında kabul durumunu doğrulayamaz. İstemci kontrolü değiştirilebilir/bypass edilebilir. Daha sonra tüm API istemcilerine karşı kesin sunucu enforcement istenirse, bunu ayrı kapsam olarak ele alıp event projeksiyonu veya auth-context değişikliği değerlendirilmelidir.

## Yapılacaklar

### Belgeleri ve ürün davranışını hazırla

- [ ] Kullanım Koşulları ve Topluluk Kuralları metinlerini yayımla; her belge için sabit sürüm, kalıcı HTTPS URL, locale ve yürürlük tarihi belirle. Ardından altı `LEGAL_*` Config Server değerini gerçek belgelerle eşleştir. Bu hazırlık yeni hesap kayıtlarını açmanın ön koşuludur.
- [x] Kabul kayıtları hesap hard-delete sırasında user ile birlikte silinir; migration FK'si ON DELETE CASCADE davranışını izler.
- [x] 29 Şubat doğumlu kullanıcılar için sistem kuralı, artık olmayan yıllarda 28 Şubat'ta 18 yaşın dolmasıdır; kontrol UTC takvim tarihine göre yapılır.

### User-service yaş kontrolü ve kabul API'si

- [x] Enjekte edilen UTC Clock kullanan ortak 18+ doğrulaması parola kaydı, OAuth onboarding ve doğum tarihi güncellemesine bağlandı.
- [x] Login ve refresh sırasında doğum tarihi doğrulanır; uygun olmayan hesaba yeni oturum verilmez. Hesap otomatik silinmez, mevcut destek/hesap silme yolu korunur.
- [x] Yaş kontrolü tüm ilgili kayıt ve oturum yazımlarından, outbox ve e-posta yan etkilerinden önce çalışır.
- [x] Güncel belge metaverisi Config Server'dan verilir; public GET /auth/legal-documents/current endpoint'i eklendi; mevcut auth route'u üzerinden sunulur.
- [x] Kabul kayıtları user-service'te belge anahtarı, sürüm, locale ve API saatinden acceptedAt ile tutulur; eski sürüm/locale yazılmaz.
- [x] Parola register ve OAuth onboarding güncel Terms/Guidelines sürümlerini ister; ilgili user, profile, identity, acceptance, outbox ve session yazımları mevcut transaction içinde kalır.
- [x] GET ve POST /user/me/legal-acceptances durum ve yeniden kabul API'leri eklendi.
- [x] Kabul tablosu additive V8 migration ile eklendi; V1–V7 değişmedi. Unique constraint, lookup index ve çok satırlı SQL kullanıldı.
- [x] Yaş ve legal belge hataları mevcut katalogda ayrılmış 360–363 kodlarıyla tanımlandı ve API dokümantasyonuna eklendi.

### Mobil istemcide UGC kapısı

- [ ] Parola ve OAuth onboarding'de iki belgeyi ayrı link/sürümle göster; açık kabul edilen sürümleri kayıt isteğine gönder.
- [ ] Var olan kullanıcı uygulamayı açtığında güncel kabul durumunu al. Eksik/eski kabul varsa yeniden kabul ekranını aç; kabul tamamlanana kadar UGC yazma kontrollerini ve ilgili ekran eylemlerini kapat.
- [ ] Kapıyı debate/argument/chat, Club ve profil içeriği, profil fotoğrafı ve Club banner oluşturma/düzenleme akışlarının hepsine uygula. Dosya yüklemede hem upload başlatma hem confirmation adımından önce istemci kontrolü yap.
- [ ] Read, raporlama, kendi içeriğini silme ve hesap silme yollarını kabul ekranı yüzünden kapatma.
- [ ] Uygulama sürüm yükseltmesini gate ile birlikte yayımla; eski istemciler UGC ekranlarına girebiliyorsa bu istemci kapısı onlar için etkin sayılmaz.

### Açılış ve doğrulama

- [ ] Yeni kullanıcı, mevcut password kullanıcısı, Google/Apple OAuth kullanıcısı ve belge sürümü değişmiş kullanıcı akışlarını test/staging ortamında doğrula.
- [x] Unit testlerde 18. doğum gününden bir gün önce, doğum gününde, gelecek tarih ve 29 Şubat sınırı doğrulandı.
- [x] Unit/integration testlerde yaş reddinde hesap, identity, token ve outbox yazımları; eski belge sürümünde kabul kaydı engellendi.
- [ ] Mobil uygulamada kabul edilmeden UGC API çağrısı gönderilmediğini ve kabulden sonra ekranın/işlemin açıldığını doğrula.
- [x] Uygulama henüz yayında olmadığından eski refresh oturumlarını iptal etme veya mevcut access token ömrünü bekleme adımı uygulanmayacak; V8 ve istemci kapısı ilk kullanıcılar alınmadan önce birlikte yayımlanmalı. Küçük yaşta hesap otomatik silinmez; destek ve hesap silme yolu korunur.
- [x] `scripts/dev.sh test user-service` ve `scripts/dev.sh test-it user-service` geçti: 268 unit ve 87 integration testi.
- [ ] Gerçek Android/iOS cihazlarında kayıt, yeniden kabul ve UGC kapısı akışlarını doğrula.

## Bu kapsamın dışında

- JWT'ye yaş veya yasal kabul claim'i eklemek.
- API Gateway ve downstream X-User-* header/filter sözleşmesini değiştirmek.
- debate-service ve file-service içinde kabul durumunu doğrulayan yeni backend guard/projection kurmak.
- Web OAuth eklemek veya OAuth sağlayıcı doğrulama, revoke, identity ya da mevcut hesap silme davranışını değiştirmek.
- Debate içeriğinin hesap silinince korunma davranışını değiştirmek.

Bu nedenle bu sürümde yasal kabul kapısı mobil uygulamanın UGC akışında zorunludur; doğrudan debate/file API çağrısına karşı kesin sunucu tarafı kısıt sağlamaz. Bu sınır ileride değişirse kapsam genişletme kararı ve ek mimari inceleme gerekir.
