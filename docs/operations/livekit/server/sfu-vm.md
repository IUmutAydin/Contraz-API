# SFU VM — LiveKit self-host kurulumu

Kapsam: LiveKit server + Caddy + Alloy — tek medya VM'i. Ön koşul: DNS hazır. İşletim: [../runbook/operations.md](../runbook/operations.md) · Oda yaşam döngüsü: [../tasks/task-04-room-lifecycle.md](../tasks/task-04-room-lifecycle.md)

## Topoloji

```text
Client ── wss://livekit.<domain> (443/tcp) ──▶ Caddy (TLS) ──▶ 127.0.0.1:7880 livekit-server
Medya: UDP 7882-7890 (mux) + TCP 7881 + TURN 3478/udp, 443/udp, 5349/tcp → doğrudan livekit
Alloy (SFU VM) ── scrape :6789 (livekit) ──▶ Grafana Cloud
```

## VM

- Zarf: en az **8 vCPU / 16 GB**, NVMe, **≥2.5 Gbit** (10 Gbit önerilir — 2.5 Gbit 100 kişilik oda için sınırda), Ubuntu LTS. Netcup RS1000 sınıfı karşılar; sipariş/deploy öncesi güncel spec doğrula. Fanout çıkış `N×(N−1)×32 kbps` → 100 kişi ≈ 316.8 Mbit ≈ 142 GB/saat; medya ~1 vCPU / 150-200 track.
- LiveKit image canlı stable tag deploy anında pinle — major'lar arası yaml key değişebilir, upgrade öncesi config diff (→ [../runbook/operations.md](../runbook/operations.md)).

## L0 OS

- [ ] UFW `default deny incoming` + SSH limit; açılan portlar yalnız §L3
- [ ] `unattended-upgrades` aktif
- [ ] NTP senkron (systemd-timesyncd) — token TTL için zorunlu
- [ ] sysctl `/etc/sysctl.d/99-livekit.conf`: `net.core.rmem_max = 16777216`, `net.core.wmem_max = 16777216`, `net.core.netdev_max_backlog = 8192`
- [ ] `LimitNOFILE=65536`; ayrı `livekit` system user — süreç root değil
- [ ] Disk %80 alarmı (cron; OBSERVABILITY host metrik toplamıyor — [../../observability/OBSERVABILITY.md](../../observability/OBSERVABILITY.md))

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
room: { auto_create: false, empty_timeout: 120, departure_timeout: 30, max_participants: 50,
        enable_remote_unmute: false, enabled_codecs: [ { mime: audio/opus } ] }
prometheus: { port: 6789 }
debug_handler_port: { port: 7070 }
logging: { level: info, json: true }
limit: { max_attributes_size: 8192, max_metadata_size: 8192, num_tracks: 400 }
```

- `rtc.udp_port: 7882-7890`: mux için port aralığı vCPU sayısına yakın olmalı (8 vCPU → 9 port); tek port tüm UDP'yi tek sokete bind eder.
- `room.auto_create: false` → token üretmeden önce idempotent `createRoom` zorunlu; aksi halde ilk katılımcı `room not found` (→ [../tasks/task-04-room-lifecycle.md](../tasks/task-04-room-lifecycle.md)).
- `keys`: `contraz-app` token üretimi (`LIVEKIT_API_KEY`) — rotasyon tek çift, §L5.
- `limit`: `max_attributes_size` `cz.*` şema tavanı → [../contract/attributes.md](../contract/attributes.md); `num_tracks: 400` default (max 8000; `-1` per-CPU ölçek; 50 kişi ≈ 50 track).

## L3 Portlar

| Port | Protokol | Public | Amaç |
|---|---|---|---|
| 80 | tcp | evet | ACME (Caddy/certbot webroot) |
| 443 | tcp + udp | evet | Caddy TLS `livekit.` + TURN/UDP |
| 7881 tcp / 7882-7890 udp | – | evet | RTC TCP fallback + UDP mux aralığı |
| 3478 / 5349 | udp / tcp | evet | TURN + TURN/TLS |
| 7880, 6789, 7070 | tcp | **hayır** | API/WS (Caddy+loopback), prometheus, pprof |

## L4 Gözlem

- [ ] Alloy scrape 6789 (`http://<bridge-gateway-IP>:6789/metrics`) — akış [../../observability/OBSERVABILITY.md](../../observability/OBSERVABILITY.md); JSON log → Alloy Docker discovery → Loki (`service=livekit`)

| Metrik | Eşik | Aksiyon |
|---|---|---|
| Sunucu CPU | > %85, 15 dk | kapasite formülü kontrolü |
| Packet loss | > %5 sürekli | mux/TURN triage |

## L5 Sertleştirme

- [ ] Secret'lar Coolify secret alanında; yaml git'te ama değerler `${ENV}` — secret commit ASLA
- [ ] Anahtar rotasyonu: yeni key ekle → deploy → geçiş bitince eskiyi sil
- [ ] 7880/6789/7070 public değil; `cap_drop: [ALL]` + `no-new-privileges` — TURN 443 bind için gerekirse `cap_add: [NET_BIND_SERVICE]`

## Doğrulama

- [ ] `curl -sf http://127.0.0.1:7880` → health yanıtı
- [ ] İki client 1:1 ses testi (UDP 7882-7890 aralığı + TURN yolu)
- [ ] Scrape (6789) ve Loki log'ları yeşil
