# SFU VM — LiveKit self-host kurulumu

Kapsam: LiveKit server + Caddy + redis-livekit + webhook hedefi — tek medya VM'i. Ön koşul: 2 VM (SFU + egress), DNS, R2 kova hazır. Egress ayrı VM'de: [egress-vm.md](egress-vm.md) · R2: [r2-storage.md](r2-storage.md) · İşletim: [../runbook/operations.md](../runbook/operations.md) · Kayıt uygulaması: [../tasks/task-05-egress-recording.md](../tasks/task-05-egress-recording.md)

## Topoloji

```text
Client ── wss://livekit.<domain> (443/tcp) ──▶ Caddy (TLS) ──▶ 127.0.0.1:7880 livekit-server
Medya: UDP 7882-7890 (mux) + TCP 7881 + TURN 3478/udp, 443/udp, 5349/tcp → doğrudan livekit
LiveKit ── webhook http://127.0.0.1:8088/api/v1/debates/voice/webhook ──▶ debate-service (loopback)
redis-livekit ── <sfu-private-ip>:6379 (yalnız private/WG arayüzü)
Egress VM ── ws://<sfu-private-ip>:7880 + redis :6379 (private/WG) ──▶ R2 (outbound 443)
Alloy (SFU VM) ── scrape :6789 (livekit) + :6790 (egress, WG üzerinden) ──▶ Grafana Cloud
```

## VM

- Zarf: en az **8 vCPU / 16 GB**, NVMe, **≥2.5 Gbit** (10 Gbit önerilir — 2.5 Gbit 100 kişilik oda için sınırda), Ubuntu LTS. Netcup RS1000 sınıfı karşılar; sipariş/deploy öncesi güncel spec doğrula. Fanout çıkış `N×(N−1)×32 kbps` → 100 kişi ≈ 316.8 Mbit ≈ 142 GB/saat; medya ~1 vCPU / 150-200 track.
- redis-livekit: `redis:8-alpine`, `<sfu-private-ip>:6379` bind + `--requirepass` (state'siz, 256mb allkeys-lru) — egress VM'in zorunlu tüketicisi (→ [egress-vm.md](egress-vm.md)).
- debate-service prod compose `ports: ["127.0.0.1:8088:8088"]` publish ekle; image canlı stable tag deploy anında pinle — major'lar arası yaml key değişebilir, upgrade öncesi config diff.

## L0 OS

- [ ] UFW `default deny incoming` + SSH limit; açılan portlar yalnız §L3
- [ ] `unattended-upgrades` aktif
- [ ] NTP senkron (systemd-timesyncd) — token TTL ve HMAC için zorunlu
- [ ] sysctl `/etc/sysctl.d/99-livekit.conf`: `net.core.rmem_max = 16777216`, `net.core.wmem_max = 16777216`, `net.core.netdev_max_backlog = 8192`
- [ ] `LimitNOFILE=65536`; ayrı `livekit` system user — süreç root değil
- [ ] Disk %80 alarmı (cron + webhook; OBSERVABILITY host metrik toplamıyor — [../../observability/OBSERVABILITY.md](../../observability/OBSERVABILITY.md))

## L1 DNS + TLS

- [ ] A kayıtları: `livekit.<domain>` ve `turn.<domain>` → SFU VM IP; Caddy site bloğu (`livekit.` kendi ACME'siyle sertifikalanır):

```caddyfile
livekit.<domain> {
	reverse_proxy 127.0.0.1:7880 {
		flush_interval -1
		transport http { read_timeout 3600s; write_timeout 3600s }
	}
}
```

- [ ] `turn.` sertifikası Caddy değil LiveKit'in kendisi tarafından kullanılır (TURN client'a doğrudan TLS) — certbot webroot + deploy-hook; reload script: cert kopyala → livekit restart, **düşük trafikli pencerede** (restart oturumları düşürür); mount ro `/etc/letsencrypt → /etc/livekit/certs/` + Caddy'ye `turn.:80` file_server webroot bloğu; `certbot renew --dry-run` doğrula
- [ ] Alternatif: yalnız **TURN/UDP 443** (`tls_port` + cert tanımsız) — `turn.` domain ve cert yükü kalkar; 5349/TLS sonradan eklenebilir

## L2 livekit.yaml

`/etc/livekit/livekit.yaml` — secret'lar Coolify env'inden render:

```yaml
port: 7880
rtc: { tcp_port: 7881, udp_port: 7882-7890, use_external_ip: true }
turn: { enabled: true, domain: turn.<domain>, tls_port: 5349, udp_port: 443,
        cert_file: /etc/livekit/certs/fullchain.pem, key_file: /etc/livekit/certs/privkey.pem }
keys:
  contraz-app: ${LIVEKIT_APP_SECRET}
  contraz-webhook: ${LIVEKIT_WEBHOOK_SECRET}
room: { auto_create: false, empty_timeout: 120, departure_timeout: 30, max_participants: 50,
        enable_remote_unmute: false, enabled_codecs: [ { mime: audio/opus } ] }
webhook:
  api_key: contraz-webhook
  urls: [ http://127.0.0.1:8088/api/v1/debates/voice/webhook ]
prometheus: { port: 6789 }
debug_handler_port: { port: 7070 }
logging: { level: info, json: true }
limit: { max_attributes_size: 8192, max_metadata_size: 8192, num_tracks: 400 }
```

- `rtc.udp_port: 7882-7890`: mux için port aralığı vCPU sayısına yakın olmalı (8 vCPU → 9 port); tek port tüm UDP'yi tek sokete bind eder.
- `room.auto_create: false` → token üretmeden önce idempotent `createRoom` zorunlu; aksi halde ilk katılımcı `room not found` (→ [../contract/webhooks.md](../contract/webhooks.md)).
- `keys`: `contraz-app` token üretimi (`LIVEKIT_API_KEY`); `contraz-webhook` webhook HMAC + egress `api_key` — rotasyon iki çift paralel §L6.
- `limit`: `max_attributes_size` `cz.*` şema tavanı → [../contract/attributes.md](../contract/attributes.md); `num_tracks: 400` default (max 8000; `-1` per-CPU ölçek; 50 kişi ≈ 50 track).
- redis bloğu yok: tek node LiveKit'e zorunlu değil — zorunluluk egress'te (→ [egress-vm.md](egress-vm.md)).

## L3 Portlar

| Port | Protokol | Public | Amaç |
|---|---|---|---|
| 80 | tcp | evet | ACME (Caddy/certbot webroot) |
| 443 | tcp + udp | evet | Caddy TLS `livekit.` + TURN/UDP |
| 7881 tcp / 7882-7890 udp | – | evet | RTC TCP fallback + UDP mux aralığı |
| 3478 / 5349 | udp / tcp | evet | TURN + TURN/TLS |
| 7880, 6789, 7070, 8088 | tcp | **hayır** | API/WS (Caddy+loopback), prometheus, pprof, webhook loopback |
| Egress VM → SFU | 7880 + 6379 tcp | – | yalnız private/WG; UFW kaynak = egress VM WG adresi |

## L4 Webhook

- [ ] debate-service prod compose `ports: ["127.0.0.1:8088:8088"]`; UFW dışa kapalı — `webhook.urls` hedefi context-path `/api/v1` gerçek
- [ ] HMAC çifti `contraz-webhook`: env `LIVEKIT_WEBHOOK_API_KEY` / `LIVEKIT_WEBHOOK_API_SECRET`, `WebhookReceiver` bean
- [ ] İmzasız istek 401 testi: `curl -i -X POST http://127.0.0.1:8088/api/v1/debates/voice/webhook -H "Content-Type: application/webhook+json" -d '{"event":"room_started"}'`
- [ ] Gateway route **EKLEME**; olay teklisi/idempotency sözleşmesi → [../contract/webhooks.md](../contract/webhooks.md)

## L5 Gözlem

- [ ] Alloy scrape 6789 (`http://<bridge-gateway-IP>:6789/metrics`) + egress 6790 (`http://<egress-private-ip>:6790/metrics`, WG) — akış [../../observability/OBSERVABILITY.md](../../observability/OBSERVABILITY.md); JSON log → Alloy Docker discovery → Loki (`service=livekit` / `service=egress`)

| Metrik | Eşik | Aksiyon |
|---|---|---|
| `livekit_egress_available` | < 1, 5 dk | egress aşağıda — [../runbook/operations.md](../runbook/operations.md) |
| Sunucu CPU | > %85, 15 dk | kapasite formülü kontrolü |
| Packet loss | > %5 sürekli | mux/TURN triage |
| Webhook 5xx | > 0, 5 dk | debate-service log + reconciler |

## L6 Sertleştirme

- [ ] Secret'lar Coolify secret alanında; yaml git'te ama değerler `${ENV}` — secret commit ASLA
- [ ] Anahtar rotasyonu iki çift paralel: yeni key ekle → deploy → geçiş bitince eskiyi sil
- [ ] 7880/6789/7070/8088 public değil; `cap_drop: [ALL]` + `no-new-privileges` — TURN 443 bind için gerekirse `cap_add: [NET_BIND_SERVICE]`
- [ ] R2 credential'ları yalnız egress container (`egress-write`) ve file-service (`backend-read`) — livekit ve debate-service'te R2 erişimi yok

## Doğrulama

- [ ] `curl -sf http://127.0.0.1:7880` → health yanıtı
- [ ] İki client 1:1 ses testi (UDP 7882-7890 aralığı + TURN yolu)
- [ ] Webhook smoke: imzalı `room_started` → debate-service 200
- [ ] Scrape'ler (6789 + 6790) ve Loki log'ları yeşil
