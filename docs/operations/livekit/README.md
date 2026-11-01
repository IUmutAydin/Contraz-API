# LiveKit Voice — Operasyon Dokümanları

LiveKit voice: sözleşmeler, uygulama task'ları, sunucu kurulumu.

## Harita

| Yol | Ne var | Ne zaman okunur |
|---|---|---|
| `contract/attributes.md` | Voice participant state sözleşmesi (`cz.*` attributes) | Kod yazmadan önce |
| `contract/permissions.md` | Token grant matrisi, endpoint yetkileri, 45x hata kodları | Kod yazmadan önce |
| `tasks/task-01..05` | Uygulama task'ları | Uygulama sırasında |
| `server/sfu-vm.md` | SFU VM kurulumu: topoloji, portlar, Caddy, livekit.yaml | VM kurarken |
| `runbook/operations.md` | Deploy sırası, upgrade, rotasyon, triage, rollback | Arıza anında |

## Uygulama sırası

| Sıra | Task | Durum | Bağımlılık |
|---|---|---|---|
| 1 | [task-01-sdk-upgrade.md](tasks/task-01-sdk-upgrade.md) — SDK 0.8.1 → 0.10.0 | ✅ tamam | yok |
| 2 | [task-02-voice-api-hardening.md](tasks/task-02-voice-api-hardening.md) — API sertleştirme (B1-B10, Y1-Y3) | ✅ tamam | task-01 |
| 3 | [task-03-attributes-state.md](tasks/task-03-attributes-state.md) — `cz.*` voice state | sırada | task-02 |
| 4 | [task-04-room-lifecycle.md](tasks/task-04-room-lifecycle.md) — oda yaşam döngüsü (createRoom, closeRoom) | sırada | task-02 (task-03 ile paralel) |
| 5 | [task-05-capacity-limits.md](tasks/task-05-capacity-limits.md) — kapasite limitleri (oda / debater / konuşmacı) | sırada | task-03 |

Sunucu işi (SFU VM kurulumu) task sırasından bağımsız paralel yürütülür.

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

- SDK 0.10.0 (`debate-service/pom.xml`); token grant matrisi, 45x hata kodları ve OkHttp timeout'ları uygulandı (task-02).
- Voice state `LiveKitRoomService.updateMicMetadata`/`updateRaiseHandMetadata`'da tek alanlı JSON replace → metotlar birbirini eziyor (B1); `cz.*` attributes şeması yok.

Eski `docs/roadmap/advanced-features/09-12` mimari inceleme dosyaları sözleşme (`contract/`), task (`tasks/`) ve sunucu (`server/`) dosyalarına dağıtıldı.
