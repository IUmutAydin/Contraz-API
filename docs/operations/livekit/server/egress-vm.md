# Egress VM — kayıt işçisi kurulumu

Kapsam: RoomComposite kayıt işçisi + R2 upload. SFU VM ayrıdır (D3): [sfu-vm.md](sfu-vm.md) · R2 kova/token: [r2-storage.md](r2-storage.md) · Kayıt sözleşmesi uygulaması: [../tasks/task-05-egress-recording.md](../tasks/task-05-egress-recording.md) · Arıza/işletim: [../runbook/operations.md](../runbook/operations.md)

## Topoloji

```text
Egress VM (ayrı VM, D3) — public port YOK, inbound YOK
   egress worker (host network): Chrome headless (RoomComposite) → OGG/Opus üretimi
      ├─ ws://<sfu-private-ip>:7880 · redis <sfu-private-ip>:6379 (private/WG)
      ├─ multipart upload ──▶ R2 contraz-voice (outbound 443)
      └─ health 127.0.0.1:9091 · metrics :6790 (WG arayüzünden erişilir) → Alloy (SFU VM, WG üzerinden)
```

## VM

- Zarf: min **4 vCPU / 8 GB**; `/tmp` ≥ 20 GB (RoomComposite scratch ≈ 14.4 MB/saat + Chrome çıktısı); **public IP portu yok** — inbound kapalı.
- NTP senkron zorunlu (token TTL/HMAC) + CPU rezervi: RoomComposite 2-6 vCPU → compose limit/reservation §L2; image pin `livekit/egress:<pin-edilecek-sürüm>`.
- Kayıt localde tutulmaz: `/tmp` yalnız geçici çıktı; nihai obje R2'de, metadata PG'de.

## L0 Ağ

- SFU bağlantısı yalnız private network / WireGuard: `ws_url` + redis `<sfu-private-ip>` üzerinden, `insecure: true` (private ağda TLS terminate yok).
- Redis SFU VM'dedir: dedicated `redis-livekit` (`redis:8-alpine`, `--requirepass`, 256mb allkeys-lru) — egress için **zorunlu** (psrpc pub-sub; LiveKit server tek node'da redis olmadan çalışır, egress çalışamaz). App cache Redis'inden ayrı örnek.
- SFU UFW: 7880/6379 yalnız egress VM WG adresine allow (→ [sfu-vm.md](sfu-vm.md) §L3); healthcheck image'de curl yoksa `/dev/tcp`/wget.

| Yön | Port | Kural |
|---|---|---|
| Inbound (public) | – | yok — tüm public portlar kapalı |
| Outbound | 443/tcp | R2 multipart upload (`egress-write` token) |
| Outbound | SFU 7880 + 6379 tcp | yalnız private/WG |
| Inbound (WG) | 6790/tcp | yalnız SFU WG adresinden Alloy scrape |

## L1 egress.yaml

`/etc/livekit/egress.yaml` — secret'lar Coolify env'inden render:

```yaml
api_key: contraz-app
api_secret: ${LIVEKIT_APP_SECRET}
ws_url: ws://<sfu-private-ip>:7880
insecure: true
redis: { address: <sfu-private-ip>:6379, username: default, password: ${REDIS_LIVEKIT_PASSWORD} }
s3: { access_key: ${R2_EGRESS_ACCESS_KEY_ID}, secret: ${R2_EGRESS_SECRET_ACCESS_KEY},
      region: auto, endpoint: https://<account-id>.r2.cloudflarestorage.com, bucket: contraz-voice }
health_port: 9091
prometheus_port: 6790
logging: { level: info, json: true }
enable_chrome_sandbox: false
```

- `api_key`/`api_secret`: LiveKit `keys` bloğundaki `contraz-app` çiftiyle birebir aynı — ayrı egress'e özgü secret kullanılmaz.
- `redis`: psrpc pub-sub zorunlu; SFU VM'deki dedicated örnek, private/WG adresle erişilir (app cache flush'ı egress'i etkilememeli).
- `s3`: storage egress config'indedir (livekit.yaml'da DEĞİL); R2 path-style → [r2-storage.md](r2-storage.md) §Egress storage.
- `enable_chrome_sandbox: false`: root olmayan süreç + seccomp kombinasyonunda sandbox başlatma sorunu üretir; izolasyon container (cap_drop) + host firewall ile.

## L2 Compose

```yaml
  egress:
    image: livekit/egress:<pin-edilecek-sürüm>
    network_mode: host
    restart: unless-stopped
    shm_size: 1gb
    cap_drop: [ALL]
    security_opt: ["no-new-privileges:true"]
    environment:
      EGRESS_CONFIG_FILE: /etc/livekit/egress.yaml
      LIVEKIT_APP_SECRET: ${LIVEKIT_APP_SECRET}
      REDIS_LIVEKIT_PASSWORD: ${REDIS_LIVEKIT_PASSWORD}
      R2_EGRESS_ACCESS_KEY_ID: ${R2_EGRESS_ACCESS_KEY_ID}
      R2_EGRESS_SECRET_ACCESS_KEY: ${R2_EGRESS_SECRET_ACCESS_KEY}
    volumes: [ "./livekit/egress.yaml:/etc/livekit/egress.yaml:ro" ]
    healthcheck: { test: ["CMD-SHELL", "curl -sf http://127.0.0.1:9091 || exit 1"], interval: 30s, retries: 3 }
    logging: { driver: json-file, options: { max-size: "10m", max-file: "5" } }
    deploy: { resources: { limits: { cpus: "6", memory: 4g }, reservations: { cpus: "2", memory: 2g } } }
```

- `network_mode: host` egress VM'de kalır ama loopback değil private (WG) arayüz — bridge NAT yok; `ports` YOK.
- `shm_size: 1gb` — Chrome paylaşılan bellek; düşük değerde render crash. `cap_drop: [ALL]` Chrome spawn'ını kısıtlayabilir → ilk deploy'da gerçek kayıtla doğrula, sorun olursa tek gerekli cap ekle.

## L3 Kayıt sözleşmesi

- Kayıt her debate'de otomatik (D1): `room_started` webhook'unda koşulsuz `startRoomCompositeEgress`.
- `stopEgress` debate kapanışında: `DEBATE_COMPLETED/CANCELLED/DEPLETED` consumer akışı; 454 yut + warn.
- `object_key` = `EgressInfo` filename; istem filepath yalnız dizin (→ [r2-storage.md](r2-storage.md)); yeniden adlandırma YOK.
- Reconciler 15 dk (leader-only): `listEgress(active)` ↔ PG tutarsızlığı → stop + finalize.

Uygulama → [../tasks/task-05-egress-recording.md](../tasks/task-05-egress-recording.md) · Webhook olay tablosu → [../contract/webhooks.md](../contract/webhooks.md) · Playback → [../tasks/task-06-playback-file-service.md](../tasks/task-06-playback-file-service.md)

## L4 Kapasite

- Eşzamanlı kayıt formülü: `floor((vCPU-2)/2)` — 8 vCPU → **3 eşzamanlı kayıt**; asgari zarf (4 vCPU) → 1.
- Eşzamanlı tartışma = eşzamanlı job (D1 otomatik kayıt); artan yük ek egress VM ile ölçeklenir — SFU VM'e egress konmaz.
- Kapasite aşımı → kayıt başlatılamaz: PG `FAILED` + retry penceresi (kuyruk yok, reddi anında döner; medya transport etkilenmez). Erken sinyal: `livekit_egress_available` < 1.

## L5 Arıza

| Arıza | Belirti | Aksiyon |
|---|---|---|
| R2 403 | egress log upload hatası | `egress-write` scope/yeniden üret → [r2-storage.md](r2-storage.md) |
| Egress unavailable | `livekit_egress_available = 0`, health 9091 down | redis erişimi + CPU limiti → restart |
| Chrome crash | encoder/render hatası | tetikleyen odayı izole: `shm_size`/`cap_drop` gözden geçir → retry |
| `/tmp` dolu | upload kesilir, R2'de eksik obje | disk boyutu + broken multipart cleanup |
| Duplicate egress | start race | PG idempotency — aktif satır varsa mevcut `egress_id` döner |
| Webhook kaybı | PG `STARTED` yok, egress aktif | reconciler `listEgress` → stop/finalize |
