# Voice Operasyon Runbook

Kapsam: deploy sırası, upgrade, sertifika, anahtar rotasyonu, triage, rollback. Kurulum: [../server/sfu-vm.md](../server/sfu-vm.md) · [../server/egress-vm.md](../server/egress-vm.md) · [../server/r2-storage.md](../server/r2-storage.md)

## Deploy sırası

| Sıra | Adım | Not |
|---|---|---|
| 1 | R2 kova + token'lar | `contraz-voice`, `egress-write`, `backend-read` → [../server/r2-storage.md](../server/r2-storage.md) |
| 2 | SFU VM | UFW/portlar → `sfu-vm.md` §L0-L3; health + imzasız webhook 401 testi |
| 3 | Egress VM | `egress.yaml` + compose; health 9091 → [../server/egress-vm.md](../server/egress-vm.md) |
| 4 | Config-server env | Coolify secret'lar: debate-service + file-service env'leri (webhook çifti, `LIVEKIT_APP_SECRET`, `RECORDING_PLAYBACK_SECRET`, R2 token'ları) |
| 5 | debate-service deploy | webhook receiver + egress istemci ([../tasks/task-04-webhook-room-lifecycle.md](../tasks/task-04-webhook-room-lifecycle.md), [../tasks/task-05-egress-recording.md](../tasks/task-05-egress-recording.md)) |
| 6 | Webhook smoke | imzasız `room_started` → 401; imzalı `room_started` → 200 |
| 7 | Canlı test | 2 client 1:1 ses; R2'de `voice/{debateId}/...` oluşumu; scrape'ler yeşil |

## Upgrade

| İşlem | Prosedür |
|---|---|
| SFU image | drain: yeni tartışma kabulünü durdur → aktif egress finalize (`stopEgress`) → odaların boşalmasını bekle (`empty_timeout`) → image pin güncelle → health → webhook testi → kabulü aç |
| Egress image | aktif kayıt varsa bekle; düşük trafik penceresinde pin güncelle → health 9091 → smoke kayıt; SFU drain prosedürüne ekleme yapılmaz (ayrı VM) |
| debate-service | Coolify rolling deploy — [../../deployment/COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md](../../deployment/COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md); deploy öncesi config diff (yaml key değişimi) |

## Sertifika

- certbot renew + deploy-hook otomatik; hata olursa `certbot renew --dry-run` logları.
- TURN restart penceresi: **düşük trafik** zamanla (restart oturumları düşürür) — prosedür → [../server/sfu-vm.md](../server/sfu-vm.md) §L1.

## Anahtar rotasyonu

- İki çift paralel; sıra: yeni key ekle (`keys` bloğu) → tüm servislere yeni secret deploy → istemciler/webhook/egress geçince eskiyi sil.
- Uyum: egress `api_key` = `contraz-app` + `LIVEKIT_APP_SECRET` çifti; webhook alıcı `contraz-webhook` çiftiyle paralel gezsin.

## Triage

| Belirti | Kontrol sırası |
|---|---|
| Ses gelmiyor | UDP 7882-7890 erişimi (`nmap -sU -p 7882-7890`) → TURN çalışıyor mu → sertifikalar → oda adı prefix `debate:` → token TTL/rejoin → clock skew (NTP ≤ 1-2 sn) |
| Kayıt oluşmuyor | egress health 9091 → redis erişimi → R2 403 (`egress-write` log) → PG `STARTED` satırı → kapasite ([../server/egress-vm.md](../server/egress-vm.md) §L4) |
| Playback 403/404 | playbackToken süresi (120 sn) → file-service presign scope → verdict `voice_recordings` → lifecycle silmiş mi → [../server/r2-storage.md](../server/r2-storage.md) |
| Webhook 401 | secret eşleşmesi: `LIVEKIT_WEBHOOK_API_KEY/SECRET` ↔ LiveKit `keys.contraz-webhook` → imza yeniden üret |

## Rollback

- Image önceki pin'e döndürülür (SFU + egress); roll-forward tercih edilir — config diff gözden geçirilir.
- PG şeması geri alınmaz: `V6__voice_recordings` additive — [../tasks/task-05-egress-recording.md](../tasks/task-05-egress-recording.md).
- Egress kapatma: tartışmalar ses transport'undan etkilenmez; kayıt kapasitesi 0 olur (`livekit_egress_available = 0` alarmı) — kayıt durumu PG + reconciler ile düzeltilir.
