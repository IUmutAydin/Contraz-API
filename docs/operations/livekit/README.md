# LiveKit Voice — Operasyon Dokümanları

LiveKit voice: sözleşmeler, sunucu kurulumu ve operasyon.

## Harita

| Yol | Ne var | Ne zaman okunur |
|---|---|---|
| `contract/attributes.md` | Voice participant state sözleşmesi (`cz.*` attributes) | Kod yazmadan önce |
| `contract/permissions.md` | Token grant matrisi, endpoint yetkileri, kapasite limitleri, 45x hata kodları | Kod yazmadan önce |
| `server/sfu-vm.md` | SFU VM kurulumu: topoloji, portlar, Caddy, livekit.yaml | VM kurarken |
| `runbook/operations.md` | Deploy sırası, upgrade, rotasyon, triage, rollback | Arıza anında |

## Uygulama sırası

Uygulama task'ları 01–05 (SDK upgrade, API sertleştirme, `cz.*` attributes, oda yaşam döngüsü, kapasite limitleri) tamamlandı; içerikleri repo geçmişinde takip edilir ve aktif sözleşme `contract/` dosyalarında yaşar. Kalan işler sunucu tarafındadır: SFU VM kurulumu ve canlı 1:1 doğrulama, yük testi.

## Sunucu

- [server/sfu-vm.md](server/sfu-vm.md) — SFU VM: LiveKit server, Caddy TLS ve Alloy kurulumu.
- [runbook/operations.md](runbook/operations.md) — deploy sırası, upgrade, anahtar rotasyonu, triage ve rollback.

## Kilitli kararlar

- **D8** — CREATOR ve MODERATOR token'da `canPublish=true` alır; ACCEPTED katılımcılar `canPublish=false` kalır, grant ile açılır.

## Kabul edilen sınırlar

- Refresh/rejoin'de mic izni sıfırlanır (yeni session); izin `/mic/grant` üzerinden yeniden talep edilir.
- Kürsü süresi sunucuda zorlanmaz; `cz.budget`/`cz.budgetLeft` bilgi amaçlıdır, kesme kararı moderatörde.
- "Kim odada" sorusu canlı `listParticipants` ile cevaplanır; ayrı cache tutulmaz.
- Kayıt/dinleme/timeline yok (kapsam dışı).
- Komut endpoint'leri idempotent: zaten sağlanmış durumda (el inikken lower/clear) 204 no-op; diğer hata kodları korunur.

## Mevcut durum

- SDK 0.10.0; `cz.*` attribute şeması tek yazıcı `VoiceStateService` + `VoiceAttributesMapper` ile uygulandı, token attributes'ına gömülür.
- Oda yaşam döngüsü explicit: token öncesi idempotent `createRoom`; COMPLETED/CANCELLED/DEPLETED'da idempotent `closeRoom`; oda yokken komutlar 204 no-op.
- Kapasite limitleri 200/20/10 (oda/debater/konuşmacı): join/accept FOR UPDATE + PG `COUNT`; konuşmacı tavanı canlı `listParticipants` sayımı (ayrıntı: [contract/permissions.md](contract/permissions.md)).
- Hata sözleşmesi: voice 450/451/452 + kapasite 404/407; LiveKit 404 hata değil no-op (→ [contract/permissions.md](contract/permissions.md)).

## Durum

- **Tamamlanan:** uygulama task'ları 01–05 (SDK 0.10.0 yükseltmesi, API diff ve 45x taksonomi, `cz.*` attributes, explicit `createRoom`/idempotent `closeRoom`, kapasite 200/20/10 ve integration testler); içerikleri repo geçmişinde ve `contract/` dosyalarında yaşar.
- **Kalan (sunucu bekliyor):** SFU VM kurulumu ve canlı 1:1 doğrulama, yük testi, Coolify'sız deploy, client sürümü (LiveKit SDK uyumu), merge.
- Teknik borç (B2/B4/B5/B6) düzeltildi ve `main`'e merge edildi.

Eski `docs/roadmap/advanced-features/09-12` mimari inceleme dosyaları sözleşme (`contract/`), tamamlanan task içerikleri repo geçmişine ve sunucu (`server/`) dosyalarına dağıtıldı.
