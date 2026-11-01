# LiveKit Voice — Operasyon Dokümanları

LiveKit voice: sözleşmeler, uygulama task'ları, sunucu kurulumu.

## Harita

| Yol | Ne var | Ne zaman okunur |
|---|---|---|
| `contract/attributes.md` | Voice participant state sözleşmesi (`cz.*` attributes) | Kod yazmadan önce |
| `contract/permissions.md` | Token grant matrisi, endpoint yetkileri, 45x hata kodları | Kod yazmadan önce |
| `contract/webhooks.md` | Webhook uç nokta, işlenen olaylar, idempotency | Webhook/egress işlerken |
| `tasks/task-01..06` | 6 numaralı uygulama task'ı | Uygulama sırasında |
| `server/sfu-vm.md` | SFU VM kurulumu: topoloji, portlar, Caddy, livekit.yaml | VM kurarken |
| `server/egress-vm.md` | Egress VM kurulumu: ağ, egress.yaml, kapasite | Egress kurarken |
| `server/r2-storage.md` | R2 kova/token, retention, playback, maliyet | R2 kurarken |
| `runbook/operations.md` | Deploy sırası, upgrade, rotasyon, triage, rollback | Arıza anında |

## Uygulama sırası

| Sıra | Task | Bağımlılık |
|---|---|---|
| 1 | [task-01-sdk-upgrade.md](tasks/task-01-sdk-upgrade.md) — SDK 0.8.1 → 0.10.0 | yok |
| 2 | [task-02-voice-api-hardening.md](tasks/task-02-voice-api-hardening.md) — API sertleştirme (B1-B10, Y1-Y3) | task-01 |
| 3 | [task-03-attributes-state.md](tasks/task-03-attributes-state.md) — `cz.*` voice state | task-02 |
| 4 | [task-04-webhook-room-lifecycle.md](tasks/task-04-webhook-room-lifecycle.md) — webhook + oda yaşam döngüsü | task-02 (task-03 ile paralel) |
| 5 | [task-05-egress-recording.md](tasks/task-05-egress-recording.md) — egress + `voice_recordings` | task-03 + task-04 |
| 6 | [task-06-playback-file-service.md](tasks/task-06-playback-file-service.md) — playback + file-service presign | task-05 |

Sunucu işleri (SFU VM ve egress VM kurulumu) task sırasından bağımsız paralel yürütülür.

## Sunucu

- [server/sfu-vm.md](server/sfu-vm.md) — SFU VM: LiveKit server, Caddy TLS, redis-livekit ve webhook loopback kurulumu.
- [server/egress-vm.md](server/egress-vm.md) — egress VM: kayıt işçisi ağı, `egress.yaml`, compose ve kapasite formülü.
- [server/r2-storage.md](server/r2-storage.md) — `contraz-voice` kova, iki R2 token, retention ve playback sözleşmesi.
- [runbook/operations.md](runbook/operations.md) — deploy sırası, upgrade, anahtar rotasyonu, triage ve rollback.

## Kilitli kararlar

- **D1** — Kayıt her debate'de otomatik; egress `room_started` webhook'unda koşulsuz başlar.
- **D3** — Egress ayrı VM'de çalışır; SFU VM'e egress container konmaz.
- **D4** — Playback URL'ini file-service üretir; debate-service yalnız kısa ömürlü `playbackToken` verir, AWS SDK eklenmez.
- **D8** — CREATOR ve MODERATOR token'da `canPublish=true` alır; ACCEPTED katılımcılar `canPublish=false` kalır, grant ile açılır.

## Kabul edilen sınırlar

- Refresh/rejoin'de mic izni sıfırlanır (yeni session); izin `/mic/grant` üzerinden yeniden talep edilir.
- Kürsü süresi sunucuda zorlanmaz; `cz.budget`/`cz.budgetLeft` bilgi amaçlıdır, kesme kararı moderatörde.
- "Kim odada" sorusu canlı `listParticipants` ile cevaplanır; ayrı cache tutulmaz.
- Konuşma geçmişi/timeline/replay yok.
- Komut endpoint'leri idempotent: zaten sağlanmış durumda (el inikken lower/clear) 204 no-op; diğer hata kodları korunur.

## Mevcut durum

- SDK 0.8.1 (`debate-service/pom.xml:99-101`); `updateParticipant`, `WebhookReceiver`, `EgressServiceClient` 0.8.1'de mevcut ama kullanılmıyor.
- Voice state `LiveKitRoomService.updateMicMetadata`/`updateRaiseHandMetadata`'da tek alanlı JSON replace → metotlar birbirini eziyor (B1); `cz.*` attributes şeması yok.
- Webhook alıcı, egress/kayıt, PG `voice_recordings`, playback akışı yok.

Eski `docs/roadmap/advanced-features/09-12` mimari inceleme dosyaları sözleşme (`contract/`), task (`tasks/`) ve sunucu (`server/`) dosyalarına dağıtıldı.
