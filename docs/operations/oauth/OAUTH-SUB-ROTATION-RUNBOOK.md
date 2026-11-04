# OAuth `sub` Rotasyon Linki — Operasyon Runbook

> Google (ve Apple) hesabı silinip aynı e-posta ile yeniden açıldığında provider yeni bir `sub` üretir.
> Contraz'da eski `(provider, old_sub)` identity'si durduğu için oturum `AUTH_METHOD_CONFLICT` ile kilitlenir.
> Otomatik link yalnız **parolasız** hesap ve **aynı provider'da mevcut identity** varsa devreye girer; parolalı hesaba asla otomatik link yapılmaz.

## 1. Tetikleyici

- Kullanıcı raporu ve API yanıtı: `AUTH_METHOD_CONFLICT` (HTTP 409, kod 312) — "This email is already registered. Use your existing sign-in method, or contact support to restore access."
- user-service logunda şu satır aranır:
  ```
  OAuth subject rotation link rejected [provider=..., maskedEmail=..., outcome=PASSWORD_ACCOUNT|NO_SAME_PROVIDER_IDENTITY]
  ```

## 2. Otomatik Link Neden Devreye Girmedi

`linkRotatedSubject` yalnızca şu iki koşulun **ikisi birden** sağlanırsa yeni `sub`'ı ekler:

1. Hedef hesap **parolasız** (OAuth-only): `users.password IS NULL`
2. Kullanıcının **aynı provider'da** en az bir `oauth_identities` kaydı var (Google sub rotasyonu için `provider='GOOGLE'`)

Koşullardan biri tutmuyorsa link reddedilir, ret nedeni helper tarafından `warn` logu ile yazılır ve yine `AUTH_METHOD_CONFLICT` döner. Log satırındaki `outcome` değerleri ret nedenini ayrıştırır: `PASSWORD_ACCOUNT` = parolalı hesap, `NO_SAME_PROVIDER_IDENTITY` = aynı provider'da identity yok. Tipik senaryo: kullanıcı Google hesabını silip aynı e-postayla yeniden açmıştır (Google `sub` değerini değiştirir), ancak Contraz hesabı parolalıdır veya eski Google identity'si yoktur.

## 3. Doğrulama Adımları

1. Kullanıcının beyanı doğrula; maskelenmiş e-postayı logdan tam adresle eşleştir (kendisinden e-posta adresini istemeden doğrulama yapma).
2. Hesabı bul:
   ```sql
   SELECT id, email FROM users WHERE LOWER(email) = LOWER('<email>');
   ```
3. İlgili identity kayıtlarını listele:
   ```sql
   SELECT id, provider, subject, deleted FROM oauth_identities WHERE user_id = <id>;
   ```
4. Elde edilen tabloda şunları teyit et:
   - `provider='GOOGLE'` kaydı var → kullanıcı OAuth-only Google hesabı.
   - Yeni `sub`, provider token doğrulamasından gelen mevcut `subject` (log/istekten); eski `sub` satırlardaki değer.

## 4. Düzeltme (Yeni `sub` INSERT)

**Yalnızca INSERT kullan.** `UPDATE` YASAK: mevcut satırın `sub`'ını güncellemek kanıt kaybına yol açar, aynı `subject` tekrar gelirse idempotent davranış sağlamaz ve audit izi bırakmaz.

```sql
INSERT INTO oauth_identities (user_id, provider, subject)
VALUES (<id>, 'GOOGLE', '<new_sub>')
RETURNING id;
```

`RETURNING id` çıktısındaki `id`, geri alma adımında kullanılacak satır kimliğidir; destek kaydına yazın.

**Paralel sign-in yarışı:** Otomatik link akışı aynı `sub` için yarışan eşzamanlı sign-in'lerde ikinci işlem `DataIntegrityViolationException` alır ve global handler bunu `RESOURCE_CONFLICT` (`391` / HTTP `409`) olarak döner. Kullanıcı isteği yenilediğinde link zaten kurulmuş olduğundan sign-in başarılı olur. Manuel INSERT sonrasında bir `391` yanıtı görülüyorsa tekrar denemeden önce bölüm 3 sorgularıyla linkin gerçekten kurulmadığını doğrulayın.

## 5. Ön Kontroller (INSERT öncesi)

| Kontrol | Sorgu / Yöntem |
|---------|----------------|
| `(provider, subject)` başka bir `user_id`'ye bağlı mı | `SELECT id, user_id, deleted FROM oauth_identities WHERE provider = 'GOOGLE' AND subject = '<new_sub>';` — sonuç VARSA ve `user_id` hedeften farklı ise **INSERT ETME**; aynı sub ikinci bir hesaba bağlanamaz, durumu destek üstüne eskalasyon kaydıyla taşı |
| UNIQUE constraint partial değil | `uq_oauth_identities_provider_subject` partial DEĞİLDİR; aynı `(provider, subject)` çifti `deleted = true` olan bir satırda bile varsa INSERT `unique constraint` ihlaliyle düşer |
| Hedef `user_id` doğru mu | Adım 3'teki `users.id` ile karşılaştır; e-posta unique olduğundan tek satır dönmeli |
| `deleted = true` kayıt var mı | Adım 3 sorgusunda `deleted` kolonuna bak; soft-delete edilmiş identity satırı varsa durumu destek kaydında belirtmeden işlem yapma |

## 6. Audit

Destek kaydına mutlaka yaz:

- İşlemi yapan kişi ve zaman damgası
- Etkilenen `user_id` ve `users.email`
- Eski `sub` ve yeni `sub`
- Kullanılan `INSERT` cümlesi

## 7. Geri Alma

Yanlış hesaba ya da hatalı `sub` ile link kurulduysa yalnızca yeni eklenen satırı, kimliğinden sil:

```sql
DELETE FROM oauth_identities WHERE id = <yeni_id>;
```

Eski `sub` satırlarına dokunma; onlar geçmiş kanıt olarak kalmalıdır.
