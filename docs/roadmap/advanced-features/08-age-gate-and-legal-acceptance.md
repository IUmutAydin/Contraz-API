# 08 — 18+ Yaş Kapısı ve UGC Öncesi Yasal Kabul

- **Karar:** Asgari yaş 18; ürün kararı kesindir.
- **Durum:** Uygulama yapılmadı; aşağıdaki işler yapılacaklar listesidir.
- **Etkilenen girişler:** E-posta/parola ve Android Google, iOS Google/Apple. Web OAuth bu belgenin kapsamına girmez.
- **OAuth bağlantısı:** Sağlayıcı işleri [07-oauth-authentication.md](07-oauth-authentication.md) içinde izlenir.

## Uygulama yaklaşımı

Kapsamı mevcut user-service kayıt ve OAuth akışlarına kabul/yaş doğrulaması eklemek ve mobil istemcide UGC öncesi zorunlu ekranı uygulamakla sınırlı tut. JWT claim'leri, Gateway header/filter sözleşmesi ve debate/file servislerinin yetkilendirmesi bu değişikliğe dahil değildir.

Bu sınırın sonucu açık olmalı: mobil uygulama UGC yazımını kabul verilene kadar engeller; debate-service ve file-service doğrudan API çağrısında kabul durumunu doğrulayamaz. İstemci kontrolü değiştirilebilir/bypass edilebilir. Daha sonra tüm API istemcilerine karşı kesin sunucu enforcement istenirse, bunu ayrı kapsam olarak ele alıp event projeksiyonu veya auth-context değişikliği değerlendirilmelidir.

## Yapılacaklar

### Belgeleri ve ürün davranışını hazırla

- [ ] Kullanım Koşulları ve Topluluk Kuralları metinlerini yayımla; her belge için sabit sürüm, kalıcı URL, locale ve yürürlük tarihi belirle.
- [ ] Kabul geçmişinin hesap hard-delete sonrası saklanma süresini ve gerekçesini migration'dan önce kararlaştır.
- [ ] 29 Şubat doğumlu kullanıcılar için 18. yaş günü sınırını açıkça belirle; tarih kütüphanesinin varsayılanına bırakma.

### User-service yaş kontrolü ve kabul API'si

- [ ] Enjekte edilen Clock kullanan ortak 18+ doğrulamasını parola kaydı, OAuth onboarding ve doğum tarihi güncellemesine bağla.
- [ ] Login ve refresh sırasında da doğum tarihini doğrula; 18 yaşından küçük kullanıcıya yeni normal oturum verme. Mevcut küçük yaştaki hesapları otomatik silme; destek/hesap silme yolunu koru.
- [ ] Yaş reddini user/profile/identity, activation, token, refresh token, outbox veya e-posta yan etkisi oluşmadan döndür.
- [ ] Güncel belge metaverisini config-server'dan ver ve istemci için public GET /legal-documents/current endpoint'i ekle.
- [ ] Kabul kayıtlarını user-service'te tut. Her satır belge anahtarı, sürüm, locale ve API saatinden acceptedAt içersin; istemcinin gönderdiği sürüm güncel config ile eşleşmeden kabul yazma.
- [ ] Parola register ve OAuth onboarding request'lerine gösterilen Terms/Guidelines sürümlerini ekle; user, profile, OAuth identity, acceptance, outbox ve session oluşturmayı mevcut transaction sınırlarında tut.
- [ ] Mevcut kullanıcılar için GET /user/me/legal-acceptances ve POST /user/me/legal-acceptances benzeri durum/yeniden kabul API'leri ekle. API adlarını sözleşme PR'ında kesinleştir.
- [ ] Kabul tablosunu yeni additive user-service V8 migration ile ekle. Mevcut V1–V7 dosyalarını düzenleme; tabloyu append-only tasarla, unique constraint ve lookup index ekle, SQL'i okunabilir çok satırlı biçimde yaz.
- [ ] Yeni, eski veya eksik belge sürümünü API hata koduyla ayırt et; sayısal error code'u mevcut katalogda yer ayırdıktan sonra belirle.

### Mobil istemcide UGC kapısı

- [ ] Parola ve OAuth onboarding'de iki belgeyi ayrı link/sürümle göster; açık kabul edilen sürümleri kayıt isteğine gönder.
- [ ] Var olan kullanıcı uygulamayı açtığında güncel kabul durumunu al. Eksik/eski kabul varsa yeniden kabul ekranını aç; kabul tamamlanana kadar UGC yazma kontrollerini ve ilgili ekran eylemlerini kapat.
- [ ] Kapıyı debate/argument/chat, Club ve profil içeriği, profil fotoğrafı ve Club banner oluşturma/düzenleme akışlarının hepsine uygula. Dosya yüklemede hem upload başlatma hem confirmation adımından önce istemci kontrolü yap.
- [ ] Read, raporlama, kendi içeriğini silme ve hesap silme yollarını kabul ekranı yüzünden kapatma.
- [ ] Uygulama sürüm yükseltmesini gate ile birlikte yayımla; eski istemciler UGC ekranlarına girebiliyorsa bu istemci kapısı onlar için etkin sayılmaz.

### Açılış ve doğrulama

- [ ] Yeni kullanıcı, mevcut password kullanıcısı, Google/Apple OAuth kullanıcısı ve belge sürümü değişmiş kullanıcı akışlarını test/staging ortamında doğrula.
- [ ] Yaş sınırını 18. doğum gününden bir gün önce, doğum gününde, gelecek tarihte ve 29 Şubat politikasında doğrula.
- [ ] Yaş reddinde hiçbir kullanıcı/identity/token/outbox/mail yan etkisi kalmadığını; eski veya değiştirilmiş belge sürümünün kaydedilmediğini doğrula.
- [ ] Mobil uygulamada kabul edilmeden UGC API çağrısı gönderilmediğini ve kabulden sonra ekranın/işlemin açıldığını doğrula.
- [ ] Yaş kapısını açmadan önce eski refresh oturumlarını iptal et ve mevcut access token'ların en uzun ömrünün dolmasını bekle. Küçük yaştaki mevcut hesaplar için destek ve hesap silme akışını yayımdan önce doğrula.
- [ ] İlgili servis test/build komutlarını repo talimatındaki scripts/dev.sh üzerinden çalıştır; gerçek Android/iOS akışlarını ayrıca doğrula.

## Bu kapsamın dışında

- JWT'ye yaş veya yasal kabul claim'i eklemek.
- API Gateway ve downstream X-User-* header/filter sözleşmesini değiştirmek.
- debate-service ve file-service içinde kabul durumunu doğrulayan yeni backend guard/projection kurmak.
- Web OAuth eklemek veya OAuth sağlayıcı doğrulama, revoke, identity ya da mevcut hesap silme davranışını değiştirmek.
- Debate içeriğinin hesap silinince korunma davranışını değiştirmek.

Bu nedenle bu sürümde yasal kabul kapısı mobil uygulamanın UGC akışında zorunludur; doğrudan debate/file API çağrısına karşı kesin sunucu tarafı kısıt sağlamaz. Bu sınır ileride değişirse kapsam genişletme kararı ve ek mimari inceleme gerekir.
