# PROD-AGENTS.md — Production Deployment

> Hedef: ARM64 VPS + Coolify + Cloudflare
> Strateji: Base config = prod-ready (`docker-compose.yaml`). Credentials env'den. Tek dosya, profil yok, flag yok. Lokal dev için `docker-compose.dev.yml` override.

---

## Durum Özeti

| Faz | İçerik | Branch | Durum |
|-----|--------|--------|-------|
| 1 | Security Hardening | `feature/prod-security-hardening` | ✅ Tamamlandı |
| 2 | Docker & Networking | `feature/prod-docker-infra` | ✅ Tamamlandı |
| 3.1 | Metrics: Prometheus + Grafana | `feature/prod-observability` | ✅ Tamamlandı |
| 3.2 | Logging: Loki + Promtail | `feature/prod-observability` | ✅ Tamamlandı |
| 3.3 | Tracing: Tempo | `feature/prod-observability` | ✅ Tamamlandı |
| 4 | R2 Migration + CDN URL | `feature/ops-prod-setup` | ⬜ Ops (bucket config ready, code done) |
| 5 | Domain & Cloudflare | — | ⬜ Ops (contraz.app alındı) |
| 6 | Kafka Prod Config | `feature/prod-kafka-config` | ✅ Tamamlandı |
| 7 | Swagger | `feature/prod-observability` | ✅ Tamamlandı |
| 8 | Prod Profile & Config | `feature/prod-docker-infra` | ✅ Tamamlandı |
| 9 | Email (Resend) | — | ⬜ Ops (hesap+domain ready) |

**Production-ready:** Faz 1 + 2 + 3 + 6 + 7 + 8 tamamlandı. Faz 4 kodu tamamlandı (CDN URL). Faz 5 + 9 ops task'leri bitince deploy yapılabilir.
**Sonra:** Branch'leri main'e merge et → Faz 4 + 5 + 9 (ops).

---

## ✅ Tamamlananlar

### Faz 1 + 2 + 3 + 6 + 7 + 8 — `feature/prod-security-hardening` + `feature/prod-docker-infra`

**Docker:**
- Zookeeper kaldırıldı → Kafka KRaft mode
- MongoDB auth aktif (MONGO_USER/PASSWORD env)
- Redis password aktif (REDIS_PASSWORD env)
- kafka-ui, minio, mail-dev → `docker-compose.dev.yml`'e taşındı (sadece lokal dev)
- Per-service DB credentials (POSTGRES_USER_DB_USER vb.)
- `docker-compose.yaml` — tek dosya prod-ready: port kapatma, resource limits (16GB VPS), health checks, monitoring her zaman açık
- Kafka: AUTO_CREATE_TOPICS_ENABLE=false, LOG_RETENTION_HOURS=168

**Config:**
- Base config'ler prod-ready: MongoDB auth URI, Redis password, LOG_LEVEL env, mail env-driven
- Eureka self-preservation env-driven
- 2 prod profile kaldı: `user-service-prod.yml` (Resend mail), `api-gateway-prod.yml` (CORS + swagger)
- Dockerfile'lara `SPRING_PROFILES_ACTIVE=prod`

**Code:**
- Debezium connector credentials: `${DB_USER}/${DB_PASSWORD}` + envsubst
- CORS: CorsConfig.java silindi, SecurityConfig config-driven
- WebSocket: config-driven origin patterns
- file.events.DLT topic eklendi (debate-service TopicConfig)
- Swagger: JWT Bearer Auth SecurityScheme + SWAGGER_ENABLED toggle
- Observability: Prometheus + Grafana + Loki + Promtail + Tempo (5 container, her zaman açık, ~2.1 GB RAM)
- Observability Faz 2: JSON logging, Loki + Promtail (Docker SD, network filter, JSON pipeline)
- Observability Faz 3: Distributed tracing (Brave bridge, Tempo, tracesToLogs/tracesToMetrics)

---

## ⬜ Kalan Code Branch'leri

### `feature/prod-observability` — Faz 3

#### Faz 3.1: Metrics (Prometheus + Grafana) ✅

| # | İşlem | Durum |
|---|-------|-------|
| 1 | `micrometer-registry-prometheus` dependency (4 servis) | ✅ |
| 2 | Shared `management:` config (prometheus,metrics expose + app tag) | ✅ |
| 3 | Servis bazlı `management:` override kaldırıldı (shared inherit) | ✅ |
| 4 | `monitoring/prometheus.yml` (4 scrape job) | ✅ |
| 5 | `monitoring/grafana/provisioning/` (datasource + dashboard provider) | ✅ |
| 6 | `docker-compose.yaml`'e Prometheus + Grafana eklendi (her zaman açık) | ✅ |
| 7 | Grafana credentials `.env`'e eklendi | ✅ |

Commit: `0ae160c` — `feat: add Prometheus + Grafana metrics stack (Phase 1 observability)`

Otomatik gelen metric'ler: JVM (heap, GC, threads), System (CPU, disk, uptime), HTTP (request count, latency, error rate), HikariCP (active/idle/pending connections), Redis (Lettuce latency), Kafka (producer/consumer metrics).

#### Faz 3.2: Logging (Loki + Promtail) ✅

| # | İşlem | Durum |
|---|-------|-------|
| 1 | JSON logging pattern ekle | ✅ |
| 2 | `monitoring/loki/loki-config.yml` oluştur | ✅ |
| 3 | `monitoring/promtail/promtail-config.yml` oluştur | ✅ |
| 4 | Loki + Promtail ekle | ✅ |
| 5 | Loki datasource ekle | ✅ |

Container: Loki (256M) + Promtail (128M) = +384 MB RAM, +510 MB disk

#### Faz 3.3: Tracing (Tempo) ✅

| # | İşlem | Durum |
|---|-------|-------|
| 1 | `micrometer-tracing-bridge-brave` + `zipkin-reporter-brave` (4 servis) | ✅ |
| 2 | Tracing config (env-driven sampling + Tempo endpoint) | ✅ |
| 3 | `monitoring/tempo/tempo-config.yml` (Zipkin receiver, local storage, metrics generator) | ✅ |
| 4 | Tempo container (her zaman açık, 256M limit) | ✅ |
| 5 | Tempo datasource (tracesToLogs + tracesToMetrics) | ✅ |

Commit: `f36608a` — `feat: add Tempo distributed tracing with Brave bridge (Phase 3 observability)`

Otomatik gelen trace verileri: HTTP request span'ları, servisler arası latency, service graph, span-metrics.
Trace→Log bağlantısı: Loki derivedFields ile log'dan trace'e atlama.
Trace→Metric bağlantısı: Tempo metrics_generator → Prometheus remote_write.

Container: Tempo (256M) = +256 MB RAM, +300 MB disk

#### Monitoring Stack Toplam

| Container | RAM Limit | Açıklama | Durum |
|-----------|-----------|----------|-------|
| Prometheus | 512M | Metric toplama | ✅ |
| Grafana | 384M | Dashboard | ✅ |
| Loki | 512M | Log deposu | ✅ |
| Promtail | 192M | Log toplayıcı | ✅ |
| Tempo | 512M | Trace deposu | ✅ |
| **Toplam** | **~2.1 GB** | | **Tamamlandı** |

Kullanım:
```bash
# Dev
docker compose -f docker-compose.yaml -f docker-compose.dev.yml up -d

# Prod (Coolify)
docker compose up -d
```

Erişim: `grafana.contraz.app` → Cloudflare Access (Faz 5)

---

## ⬜ Ops Task'ler (Deploy Sırasında)

### Faz 1.1 — Secret Rotation

```bash
openssl rand -base64 64  # JWT_SECRET
openssl rand -base64 64  # GATEWAY_SECRET
openssl rand -base64 48  # POSTGRES_PASSWORD (superuser)
openssl rand -base64 48  # POSTGRES_USER_DB_PASSWORD
openssl rand -base64 48  # POSTGRES_DEBATE_DB_PASSWORD
openssl rand -base64 48  # POSTGRES_FILE_DB_PASSWORD
openssl rand -base64 48  # REDIS_PASSWORD
openssl rand -base64 48  # MONGO_PASSWORD
openssl rand -base64 48  # DEBEZIUM_DB_PASSWORD
```

Tüm değerler Coolify env'lerine girilecek.

### Faz 1.2 — PostgreSQL Dedicated User'lar

Her DB'ye superuser ile bağlanıp çalıştır:

```sql
-- user_db
CREATE USER user_svc WITH PASSWORD '<POSTGRES_USER_DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE user_db TO user_svc;

-- debate_db
CREATE USER debate_svc WITH PASSWORD '<POSTGRES_DEBATE_DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE debate_db TO debate_svc;

-- file_db
CREATE USER file_svc WITH PASSWORD '<POSTGRES_FILE_DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE file_db TO file_svc;

-- Her DB'de (Debezium CDC için)
CREATE USER debezium WITH REPLICATION PASSWORD '<DEBEZIUM_DB_PASSWORD>';
GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
```

Coolify env:
```
POSTGRES_USER_DB_USER=user_svc
POSTGRES_USER_DB_PASSWORD=<strong>
POSTGRES_DEBATE_DB_USER=debate_svc
POSTGRES_DEBATE_DB_PASSWORD=<strong>
POSTGRES_FILE_DB_USER=file_svc
POSTGRES_FILE_DB_PASSWORD=<strong>
DEBEZIUM_DB_USER=debezium
DEBEZIUM_DB_PASSWORD=<strong>
```

### Faz 4 — R2 Migration

| # | İşlem |
|---|-------|
| 1 | Cloudflare R2'de `contraz-private` (debate files) ve `contraz-public` (profile pictures) bucket oluştur |
| 2 | `contraz-public`'a custom domain bağla: `media.contraz.app` |
| 3 | R2 API token oluştur (Access Key + Secret) |
| 4 | Coolify env güncelle |

Coolify env:
```
STORAGE_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com
STORAGE_PRESIGN_ENDPOINT=
STORAGE_ACCESS_KEY=<r2-key>
STORAGE_SECRET_KEY=<r2-secret>
STORAGE_DEBATE_BUCKET=contraz-private
STORAGE_PROFILES_BUCKET=contraz-public
STORAGE_REGION=auto
STORAGE_PATH_STYLE=false
STORAGE_AUTO_CREATE=false
STORAGE_PROFILES_PUBLIC_URL=https://media.contraz.app
```

### Faz 5 — Domain & Cloudflare

| # | İşlem |
|---|-------|
| 1 | DNS: `api.contraz.app` → VPS IP (Proxied), `media.contraz.app` → R2 contraz-public, `grafana.contraz.app` → Grafana:3000 |
| 2 | SSL: Full (Strict) |
| 3 | Firewall: `/actuator/*` block, `/swagger-ui/*` IP whitelist, `/api/v1/auth/*` rate limit 20/dk |
| 4 | grafana.contraz.app → Cloudflare Access (SSO) |
| 5 | Cache bypass page rule: `api.contraz.app/*` |

### Faz 9 — Email (Resend)

| # | İşlem |
|---|-------|
| 1 | ✅ Resend hesabı açıldı |
| 2 | ✅ `contraz.app` domain'i Resend'e eklendi |
| 3 | Resend API key al |
| 4 | DNS: MX, SPF, DKIM, DMARC kayıtlarını Cloudflare'e ekle (Resend dashboard'tan değerleri al) |
| 5 | Coolify env: `MAIL_HOST=smtp.resend.com`, `MAIL_PORT=465`, `MAIL_USERNAME=resend`, `MAIL_PASSWORD=<api-key>` |

Config `user-service-prod.yml`'de hazır.

---

## Dev vs Prod Farkı

| Bileşen | Dev (`.env`) | Prod (Coolify) |
|---------|-------------|----------------|
| PG superuser | `admin`/`1234` | `admin`/`<strong>` |
| Servis DB user | `admin`/`1234` | `user_svc`/`debate_svc`/`file_svc` + `<strong>` |
| MongoDB | `admin`/`secret` | `admin`/`<strong>` |
| Redis | parolasız | `<strong>` |
| Mail | `mail-dev` container | `smtp.resend.com` |
| Storage | MinIO container | Cloudflare R2 |
| CORS origins | `localhost:3000,localhost:5173` | (boş — mobil app CORS'a takılmaz) |
| Swagger | varsayılan açık | `SWAGGER_ENABLED=false` |
| Kafka topics | auto-create açık | auto-create kapalı |
| Log level | `INFO` (env ile `DEBUG` yapılabilir) | `INFO` |
| Eureka self-preservation | env ile kapatılabilir | açık |

**Kod değişmiyor.** Tüm fark env variable'lardan kaynaklanıyor.

---

## Maliyet

| Kale | Fiyat |
|------|-------|
| Domain (`contraz.app`) | ~$1/ay |
| VPS Hetzner CAX31 (4vCPU/16GB) | ~€20/ay |
| Cloudflare | $0 |
| R2 (10GB ücretsiz) | ~$0-2/ay |
| Resend (100/gün ücretsiz) | $0 |
| **Toplam** | **~$22/ay** |

---

## Deploy Checklist

### Deploy Öncesi (Local)

- [ ] Branch'leri main'e merge et (security-hardening → docker-infra → kafka-config → observability)
- [ ] R2: `contraz-private` ve `contraz-public` bucket oluştur
- [ ] R2: `contraz-public`'a `media.contraz.app` custom domain bağla
- [ ] R2: API token oluştur → `STORAGE_ENDPOINT`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`, `STORAGE_PROFILES_PUBLIC_URL` env hazırla
- [ ] ✅ Resend: Hesap açıldı, domain eklendi
- [ ] Resend: API key al → DNS (MX, SPF, DKIM, DMARC) kayıtlarını Cloudflare'e ekle → `MAIL_PASSWORD` env hazırla
- [ ] Tüm secret'ları üret (`openssl rand -base64 64/48`)
- [ ] Coolify env listesini hazırla (tüm değişkenler)

### VPS Kurulumu

- [ ] Coolify kur + GitHub repo bağla
- [ ] Compose path: `/docker-compose.yaml` (tek dosya, flag BOŞ)
- [ ] Tüm env'leri gir (şifreler, R2, Resend, JWT, vb.)
- [ ] Deploy tetikle

### Deploy Sonrası (SSH)

- [ ] `docker compose ps` → tümü healthy mı?
- [ ] `curl http://localhost:8080/actuator/health` → API Gateway UP
- [ ] Kayıt testi: `POST /api/v1/auth/register` → email geldi mi?
- [ ] Debate oluşturma testi (JWT ile)
- [ ] File upload testi (R2'ye yazıyor mu?)
- [ ] WebSocket testi (`ws://<VPS>:8080/api/v1/ws`)
- [ ] Debezium connector register: `ssh -L 8083:localhost:8083` + `bash scripts/deploy-connectors.sh`
- [ ] Grafana: login → dashboard import (ID: 12900, 4701)

### Domain + Cloudflare (Deploy sonrası)

- [ ] `api.contraz.app` → VPS IP (Proxied)
- [ ] `media.contraz.app` → R2 contraz-public bucket (Custom Domain)
- [ ] `grafana.contraz.app` → VPS:3000
- [ ] SSL: Full (Strict)
- [ ] Cloudflare Access: `grafana.contraz.app` → email OTP
- [ ] Firewall: `/actuator/*` block, `/swagger-ui/*` IP whitelist
- [ ] `SWAGGER_ENABLED=false` env ekle

### PostgreSQL Dedicated User'lar

```sql
-- Her DB'de superuser ile:
CREATE USER user_svc WITH PASSWORD '<POSTGRES_USER_DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE user_db TO user_svc;

CREATE USER debate_svc WITH PASSWORD '<POSTGRES_DEBATE_DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE debate_db TO debate_svc;

CREATE USER file_svc WITH PASSWORD '<POSTGRES_FILE_DB_PASSWORD>';
GRANT ALL PRIVILEGES ON DATABASE file_db TO file_svc;

CREATE USER debezium WITH REPLICATION PASSWORD '<DEBEZIUM_DB_PASSWORD>';
GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
```

### VPS Kaynak Kullanımı

| Grup | Memory Limit | Memory Rezervasyon |
|------|-------------|-------------------|
| Altyapı (PG×3 + Mongo + Redis + Kafka + Connect) | 5.5 GB | 2.88 GB |
| Platform (Config + Eureka) | 0.5 GB | 0.25 GB |
| Uygulama (Gateway + User + Debate + File) | 2.5 GB | 1.28 GB |
| Monitoring (Prom + Graf + Loki + Tempo + Promtail) | 2.1 GB | 1.05 GB |
| **Toplam** | **~10.6 GB** | **~5.5 GB** |
| **Boş (ek uygulama için)** | **~5.4 GB** | — |
