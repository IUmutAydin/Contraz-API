# Voice Operasyon Runbook

Kapsam: deploy sırası, upgrade, sertifika, anahtar rotasyonu, triage, rollback. Kurulum: [../server/sfu-vm.md](../server/sfu-vm.md)

## Deploy sırası

| Sıra | Adım | Not |
|---|---|---|
| 1 | SFU VM | UFW/portlar → `sfu-vm.md` §L0-L3; health (`curl -sf http://127.0.0.1:7880`) |
| 2 | Config-server env | Coolify secret'lar: debate-service env'leri (`LIVEKIT_API_KEY`, `LIVEKIT_APP_SECRET`) |
| 3 | debate-service deploy | oda yaşam döngüsü: token öncesi idempotent `createRoom`, lifecycle close, oda yok → komut 204 no-op (→ [../contract/permissions.md](../contract/permissions.md)) |
| 4 | Canlı test | 2 client 1:1 ses; scrape 6789 ve Loki log'ları yeşil |

## Upgrade

| İşlem | Prosedür |
|---|---|
| SFU image | drain: yeni tartışma kabulünü durdur → odaların boşalmasını bekle (`empty_timeout`) → image pin güncelle → health → kabulü aç |
| debate-service | Coolify rolling deploy — [../../deployment/COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md](../../deployment/COOLIFY-SERVICE-ROLLING-DEPLOYMENT-RUNBOOK.md); deploy öncesi config diff (yaml key değişimi) |

## Sertifika

- certbot renew + deploy-hook otomatik; hata olursa `certbot renew --dry-run` logları.
- TURN restart penceresi: **düşük trafik** zamanla (restart oturumları düşürür) — prosedür → [../server/sfu-vm.md](../server/sfu-vm.md) §L1.

## Anahtar rotasyonu

- Tek çift (`contraz-app`); sıra: yeni key ekle (`keys` bloğu) → debate-service'e yeni secret deploy → geçiş bitince eskiyi sil.

## Triage

| Belirti | Kontrol sırası |
|---|---|
| Ses gelmiyor | UDP 7882-7890 erişimi (`nmap -sU -p 7882-7890`) → TURN çalışıyor mu → sertifikalar → oda adı prefix `debate:` → token TTL/rejoin → clock skew (NTP ≤ 1-2 sn) |

## Rollback

- Image önceki pin'e döndürülür (SFU); roll-forward tercih edilir — config diff gözden geçirilir.
