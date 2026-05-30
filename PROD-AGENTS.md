# PROD-AGENTS.md — Production Deployment

> Hedef: ARM64 VPS + Coolify + Cloudflare
> Strateji: Base config = prod-ready. Credentials env'den. `docker-compose.prod.yml` sadece port/limit/health.

---

## Durum Özeti

| Faz | İçerik | Branch | Durum |
|-----|--------|--------|-------|
| 1 | Security Hardening | `feature/prod-security-hardening` | ✅ Tamamlandı |
| 2 | Docker & Networking | `feature/prod-docker-infra` | ✅ Tamamlandı |
| 3 | Observability | `feature/prod-observability` | ⬜ Bekliyor |
| 4 | R2 Migration | — | ⬜ Ops (Dashboard) |
| 5 | Domain & Cloudflare | — | ⬜ Ops (Dashboard) |
| 6 | Kafka Prod Config | `feature/prod-kafka-config` | 🔶 Kısmen (6.3 kaldı) |
| 7 | Swagger | `feature/prod-observability` | ⬜ Bekliyor |
| 8 | Prod Profile & Config | `feature/prod-docker-infra` | ✅ Tamamlandı |
| 9 | Email (Resend) | — | ⬜ Ops (Dashboard) |

**Production-ready:** Faz 1 + 2 + 8 tamamlandı. Faz 4 + 5 ops task'leri bitince deploy yapılabilir.
**Sonra:** Faz 3 (Observability) + Faz 7 (Swagger). Faz 6.3 tek satırlık fix.

---

## ✅ Tamamlananlar

### Faz 1 + 2 + 6 + 8 — `feature/prod-security-hardening` + `feature/prod-docker-infra`

**Docker:**
- Zookeeper kaldırıldı → Kafka KRaft mode
- MongoDB auth aktif (MONGO_USER/PASSWORD env)
- Redis password aktif (REDIS_PASSWORD env)
- kafka-ui, minio, mail-dev → `profiles: [dev]`
- Per-service DB credentials (POSTGRES_USER_DB_USER vb.)
- `docker-compose.prod.yml` oluşturuldu (port kapatma, resource limits, health checks)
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

---

## ⬜ Kalan Code Branch'leri

### `feature/prod-observability` — Faz 3 + Faz 7

**Faz 3: Observability**

| # | İşlem | Dosya |
|---|-------|-------|
| 1 | `micrometer-registry-prometheus` dependency ekle | user/debate/file/api-gateway `pom.xml` |
| 2 | Actuator expose güncelle (prometheus,metrics) | `configs/application.yml` |
| 3 | Prometheus scrape config oluştur | `monitoring/prometheus.yml` |
| 4 | Log format JSON | `configs/application.yml` |
| 5 | Monitoring docker stack oluştur | `docker-compose.monitoring.yml` |
| 6 | DB exporters ekle | `docker-compose.monitoring.yml` |

`docker-compose.monitoring.yml` servisleri (toplam ~1.1 GB):
- Prometheus (256M) + Grafana (256M) + Loki (256M) + Promtail (128M) + Tempo (256M)

Kullanım: `docker compose -f docker-compose.yml -f docker-compose.prod.yml -f docker-compose.monitoring.yml up -d`

**Faz 7: Swagger**

| # | İşlem | Dosya |
|---|-------|-------|
| 1 | OpenAPI SecurityScheme bean ekle | user/debate/file `BeanConfig.java` |
| 2 | Swagger toggle: `${SWAGGER_ENABLED:false}` | `configs/application.yml` |

### `feature/prod-kafka-config` — Faz 6.3

| # | İşlem | Dosya |
|---|-------|-------|
| 1 | `file.events.DLT` topic ekle | `debate-service/.../kafka/config/TopicConfig.java` |

Tek satırlık ekleme. Mevcut topic tanımlarının yanına DLT topic bean'i eklenecek.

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
| 1 | Cloudflare R2'de `debate-app-files` ve `debate-app-profiles` bucket oluştur |
| 2 | R2 API token oluştur |
| 3 | Coolify env güncelle |

Coolify env:
```
STORAGE_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com
STORAGE_PRESIGN_ENDPOINT=
STORAGE_ACCESS_KEY=<r2-key>
STORAGE_SECRET_KEY=<r2-secret>
STORAGE_DEBATE_BUCKET=debate-app-files
STORAGE_PROFILES_BUCKET=debate-app-profiles
STORAGE_REGION=auto
STORAGE_PATH_STYLE=false
STORAGE_AUTO_CREATE=false
```

### Faz 5 — Domain & Cloudflare

| # | İşlem |
|---|-------|
| 1 | DNS: `api.debate.app` → Coolify (Proxied), `ws.debate.app` → Gateway, `grafana.debate.app` → Grafana |
| 2 | SSL: Full (Strict) |
| 3 | Firewall: `/actuator/*` block, `/swagger-ui/*` IP whitelist, `/api/v1/auth/*` rate limit 20/dk |
| 4 | grafana.debate.app → Cloudflare Access (SSO) |
| 5 | Cache bypass page rule: `api.debate.app/*` |

### Faz 9 — Email (Resend)

| # | İşlem |
|---|-------|
| 1 | https://resend.com hesabı aç |
| 2 | API key al |
| 3 | DNS TXT record'ları ekle (SPF, DKIM, DMARC) |
| 4 | Coolify env: `MAIL_HOST=smtp.resend.com`, `MAIL_PORT=465`, `MAIL_USERNAME=resend`, `MAIL_PASSWORD=<api-key>` |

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
| CORS origins | `localhost:3000,localhost:5173` | `debate.app,app.debate.app` |
| Swagger | varsayılan açık | `SWAGGER_ENABLED=false` |
| Kafka topics | auto-create açık | auto-create kapalı |
| Log level | `INFO` (env ile `DEBUG` yapılabilir) | `INFO` |
| Eureka self-preservation | env ile kapatılabilir | açık |

**Kod değişmiyor.** Tüm fark env variable'lardan kaynaklanıyor.

---

## Maliyet

| Kale | Fiyat |
|------|-------|
| Domain | ~$1/ay |
| VPS Hetzner CAX21 (4vCPU/8GB) | ~€10/ay |
| Cloudflare | $0 |
| R2 (10GB ücretsiz) | ~$0-2/ay |
| Resend (100/gün ücretsiz) | $0 |
| **Toplam** | **~$12/ay** |
