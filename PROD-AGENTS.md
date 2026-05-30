# PROD-AGENTS.md — Production Deployment Action Plan

> Debate App production deployment adımları. Her faz doğrudan ne yapılacağını belirtir.
> Hedef: ARM64 VPS + Coolify + Cloudflare

## Faz → Branch Eşlemesi

| Faz | Branch | Not |
|-----|--------|-----|
| Faz 1: Security Hardening | `feature/prod-security-hardening` | Config + code changes |
| Faz 2: Docker & Networking | `feature/prod-docker-infra` | docker-compose.prod.yml, resources, health checks |
| Faz 3: Observability | `feature/prod-observability` | Prometheus, Grafana, Loki, exporters |
| Faz 4: R2 Migration | `feature/prod-docker-infra` | Env variables (docker-compose zaten bu branch'te) |
| Faz 5: Domain & Cloudflare | ❌ Branch gerekmez | Sadece Cloudflare Dashboard + DNS |
| Faz 6: Kafka & Debezium Prod Config | `feature/prod-kafka-config` | Topic config, retention |
| Faz 7: Swagger | `feature/prod-observability` | Config toggle + OpenAPI beans |
| Faz 8: Prod Profile & Config | `feature/prod-docker-infra` | Prod YAML dosyaları + Dockerfile |
| Faz 9: Email (Resend) | `feature/prod-docker-infra` | user-service-prod.yml zaten Faz 8'de |
| Faz 10: Maliyet Planı | ❌ Branch gerekmez | Sadece bilgi |

> **Strateji:** Base config'ler prod-ready (INFO logging, env-driven mail, self-preservation on). Credentials env'den gelir. Sadece 2 servis için prod override var (user-service → Resend mail, api-gateway → CORS origins + swagger toggle). `docker-compose.yml` base = prod-ready, MongoDB auth + Redis password dahil. Dev araçları `profiles: [dev]`. `docker-compose.prod.yml` sadece port kapatma + resource limits + health checks.

---

## Faz 1: Security Hardening (Öncelik: KRİTİK) — `feature/prod-security-hardening`

### 1.1 Secret Rotation

| # | İşlem | Komut / Dosya |
|---|-------|---------------|
| 1 | JWT_SECRET yeniden üret | `openssl rand -base64 64` → Coolify env `JWT_SECRET` |
| 2 | GATEWAY_SECRET yeniden üret | `openssl rand -base64 64` → Coolify env `GATEWAY_SECRET` |
| 3 | PostgreSQL password yeniden üret | `openssl rand -base64 48` → `POSTGRES_PASSWORD`, tüm `POSTGRES_*_DB_PASSWORD` |
| 4 | Redis password ekle | `openssl rand -base64 48` → `REDIS_PASSWORD` |
| 5 | R2 Access Key / Secret Key oluştur | Cloudflare Dashboard → R2 → Manage R2 API Tokens → Create API token |

### 1.2 PostgreSQL Dedicated User'lar

Her DB için ayrı user oluştur. `admin`/`1234` kullanmayı bırak.

```sql
-- Her DB'ye bağlanıp çalıştır (init script veya Flyway migration)
CREATE USER user_svc WITH PASSWORD '${POSTGRES_USER_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON DATABASE user_db TO user_svc;

CREATE USER debate_svc WITH PASSWORD '${POSTGRES_DEBATE_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON DATABASE debate_db TO debate_svc;

CREATE USER file_svc WITH PASSWORD '${POSTGRES_FILE_DB_PASSWORD}';
GRANT ALL PRIVILEGES ON DATABASE file_db TO file_svc;

CREATE USER debezium WITH REPLICATION PASSWORD '${DEBEZIUM_DB_PASSWORD}';
GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
```

**Coolify env güncelle:**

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

**Config-server prod profillerini güncelle** (Faz 8 ile birlikte):

| Dosya | Değişiklik |
|-------|-----------|
| `config-server/.../configs/user-service-prod.yml` | `username: ${POSTGRES_USER_DB_USER}`, `password: ${POSTGRES_USER_DB_PASSWORD}` |
| `config-server/.../configs/debate-service-prod.yml` | `username: ${POSTGRES_DEBATE_DB_USER}`, `password: ${POSTGRES_DEBATE_DB_PASSWORD}` |
| `config-server/.../configs/file-service-prod.yml` | `username: ${POSTGRES_FILE_DB_USER}`, `password: ${POSTGRES_FILE_DB_PASSWORD}` |

> **Not:** Base config'ler per-service env var'larına güncellendi (`${POSTGRES_USER_DB_USER}` vb.). `docker-compose.yml` servis environment blokları da güncellendi. `.env` dosyasına per-service değişkenler eklendi. `POSTGRES_USER` / `POSTGRES_PASSWORD` sadece PostgreSQL container initialization için kalır (superuser oluşturma).

### 1.3 MongoDB Authentication

`docker-compose.yml`'de MongoDB'ya auth eklendi:

```yaml
mongodb:
  environment:
    MONGO_INITDB_ROOT_USERNAME: ${MONGO_USER:-admin}
    MONGO_INITDB_ROOT_PASSWORD: ${MONGO_PASSWORD:-secret}
  command: mongod --auth
```

`config-server/.../configs/application.yml` → MongoDB URI güncelle:
```
mongodb://${MONGO_USER:admin}:${MONGO_PASSWORD:secret}@mongodb:27017/debate_db?authSource=admin
```

### 1.4 Redis Password

`docker-compose.yml`'de Redis'e password eklendi:

```yaml
redis:
  command: redis-stack-server --requirepass ${REDIS_PASSWORD:-}
```

Config-server `application.yml`:
```yaml
spring:
  data:
    redis:
      password: ${REDIS_PASSWORD:}
```

### 1.5 Debezium Credential Env Substitution

`debezium/register-*-connector.json` dosyalarında hardcoded `admin`/`1234` → placeholder yap:

```json
"database.user": "${DB_USER}",
"database.password": "${DB_PASSWORD}",
```

`scripts/deploy-connectors.sh` güncelle — `envsubst` ile substitution:

```bash
envsubst < "$DEBEZIUM_DIR/register-debate-outbox-connector.json" | \
  curl -s --max-time 15 -X POST "$CONNECT_URL/connectors" \
    -H "Content-Type: application/json" -d @-
```

Her connector için env export:
```bash
export DB_USER=${DEBEZIUM_DB_USER}
export DB_PASSWORD=${DEBEZIUM_DB_PASSWORD}
```

### 1.6 CORS Cleanup

| # | İşlem | Dosya |
|---|-------|-------|
| 1 | `CorsConfig.java` dosyasını sil | `api-gateway/.../config/CorsConfig.java` |
| 2 | `SecurityConfig.java`'daki CORS'u config-driven yap | `api-gateway/.../config/SecurityConfig.java` |
| 3 | CORS origins env variable yap | `config-server/.../configs/api-gateway.yml` |
| 4 | WebSocket CORS'u güncelle | `debate-service/.../config/WebSocketConfig.java` |

**`configs/api-gateway.yml` CORS bölümü:**

```yaml
cors:
  allowed-origins: ${CORS_ALLOWED_ORIGINS:http://localhost:3000,http://localhost:5173}
  allowed-methods: GET,POST,PUT,PATCH,DELETE,OPTIONS
  allowed-headers: "*"
  allow-credentials: true
```

Prod `CORS_ALLOWED_ORIGINS` env: `https://app.debate.app,https://debate.app`

**`WebSocketConfig.java`:** `setAllowedOriginPatterns("*")` → `setAllowedOriginPatterns(List.of(allowedOrigins.split(",")))`

---

## Faz 2: Docker & Networking (Öncelik: KRİTİK) — `feature/prod-docker-infra`

### 2.1 docker-compose.prod.yml Oluştur

Dosya: `docker-compose.prod.yml` (root dizin)

```yaml
services:
  postgres-user:
    ports: !override []
  postgres-debate:
    ports: !override []
  postgres-file:
    ports: !override []
  mongodb:
    ports: !override []
  redis:
    ports: !override []
  kafka:
    ports: !override []
    environment:
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"
      KAFKA_LOG_RETENTION_HOURS: 168
  kafka-connect:
    ports: !override []
  eureka-server:
    ports: !override []
```

Coolify: `docker compose -f docker-compose.yml -f docker-compose.prod.yml up -d`

> **Not:** No kafka-ui, minio, mail-dev, zookeeper entries — they're either `profiles: [dev]` in base or removed entirely (zookeeper → KRaft).

### 2.2 Resource Limits

`docker-compose.prod.yml`'e ekle (8 GB VPS için, toplam ~5.5 GB):

```yaml
services:
  postgres-user:    { deploy: { resources: { limits: { memory: 512M }, reservations: { memory: 256M } } } }
  postgres-debate:  { deploy: { resources: { limits: { memory: 768M }, reservations: { memory: 384M } } } }
  postgres-file:    { deploy: { resources: { limits: { memory: 256M }, reservations: { memory: 128M } } } }
  mongodb:          { deploy: { resources: { limits: { memory: 512M }, reservations: { memory: 256M } } } }
  redis:            { deploy: { resources: { limits: { memory: 256M }, reservations: { memory: 128M } } } }
  zookeeper:        { deploy: { resources: { limits: { memory: 256M } } } }
  kafka:            { deploy: { resources: { limits: { memory: 768M }, reservations: { memory: 512M } } } }
  kafka-connect:    { deploy: { resources: { limits: { memory: 512M } } } }
  config-server:    { deploy: { resources: { limits: { memory: 256M } } } }
  eureka-server:    { deploy: { resources: { limits: { memory: 256M } } } }
  api-gateway:      { deploy: { resources: { limits: { memory: 384M } } } }
  user-service:     { deploy: { resources: { limits: { memory: 384M } } } }
  debate-service:   { deploy: { resources: { limits: { memory: 512M } } } }
  file-service:     { deploy: { resources: { limits: { memory: 256M } } } }
```

### 2.3 Eksik Health Check'ler

`docker-compose.prod.yml`'e ekle:

```yaml
zookeeper:
  healthcheck:
    test: ["CMD-SHELL", "echo ruok | nc localhost 2181 | grep imok"]
    interval: 10s
    timeout: 5s
    retries: 5

kafka:
  healthcheck:
    test: ["CMD-SHELL", "kafka-broker-api-versions --bootstrap-server localhost:9092"]
    interval: 15s
    timeout: 10s
    retries: 5

api-gateway:
  healthcheck:
    test: ["CMD", "wget", "-qO", "/dev/null", "http://localhost:8080/actuator/health"]
    interval: 15s
    timeout: 5s
    retries: 5
    start_period: 30s

user-service:
  healthcheck:
    test: ["CMD", "wget", "-qO", "/dev/null", "http://localhost:8081/api/v1/actuator/health"]
    interval: 15s
    timeout: 5s
    retries: 5
    start_period: 60s

debate-service:
  healthcheck:
    test: ["CMD", "wget", "-qO", "/dev/null", "http://localhost:8088/api/v1/actuator/health"]
    interval: 15s
    timeout: 5s
    retries: 5
    start_period: 60s
```

### 2.4 ARM Uyumsuzluk Fix

| # | Image | Sorun | Çözüm |
|---|-------|-------|-------|
| 1 | `maildev/maildev` | ARM64 build yok | Prod'da `profiles: [dev]` zaten kaldırıldı. Dev'de `--platform linux/amd64` veya `axllent/mailpit` |
| 2 | `tchiotludo/akhq` | ARM64 değişken | Prod'da `profiles: [dev]` zaten kaldırıldı |

### 2.5 Kafka KRaft Mode

Zookeeper kaldırıldı, Kafka KRaft (controller-only) mode kullanılıyor:

```yaml
kafka:
  environment:
    KAFKA_NODE_ID: 1
    KAFKA_PROCESS_ROLES: broker,controller
    KAFKA_CONTROLLER_QUORUM_VOTERS: 1@kafka:9093
    KAFKA_CONTROLLER_LISTENER_NAMES: CONTROLLER
    CLUSTER_ID: "MkU3OEVBNTcwNTJENDM2Qk"
```

Zookeeper container yok. Kafka tek başına çalışıyor.

---

## Faz 3: Observability (Öncelik: YÜKSEK) — `feature/prod-observability`

### 3.1 Prometheus Metrics

| # | İşlem | Dosya |
|---|-------|------|
| 1 | `micrometer-registry-prometheus` dependency ekle | `user-service/pom.xml`, `debate-service/pom.xml`, `file-service/pom.xml`, `api-gateway/pom.xml` |
| 2 | Actuator expose güncelle | `config-server/.../configs/application.yml` |
| 3 | Prometheus scrape config yaz | `monitoring/prometheus.yml` |

**`application.yml` güncelleme:**

```yaml
management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics
  endpoint:
    health:
      show-details: always
    prometheus:
      enabled: true
  metrics:
    tags:
      service: ${spring.application.name}
```

### 3.2 Log Format JSON

`config-server/.../configs/application.yml`:

```yaml
logging:
  pattern:
    console: '{"time":"%d","level":"%p","service":"${spring.application.name}","trace":"%X{traceId:-}","span":"%X{spanId:-}","logger":"%c","msg":"%m"}%n'
```

### 3.3 Docker Compose Monitoring Stack

Dosya: `docker-compose.monitoring.yml`

```yaml
services:
  prometheus:
    image: prom/prometheus:latest
    container_name: debate-app-prometheus
    volumes:
      - ./monitoring/prometheus.yml:/etc/prometheus/prometheus.yml
      - prometheus_data:/prometheus
    networks: [debate-network]
    deploy: { resources: { limits: { memory: 256M } } }

  grafana:
    image: grafana/grafana:latest
    container_name: debate-app-grafana
    volumes: [grafana_data:/var/lib/grafana]
    networks: [debate-network]
    deploy: { resources: { limits: { memory: 256M } } }

  loki:
    image: grafana/loki:latest
    container_name: debate-app-loki
    volumes: [loki_data:/loki]
    networks: [debate-network]
    deploy: { resources: { limits: { memory: 256M } } }

  promtail:
    image: grafana/promtail:latest
    container_name: debate-app-promtail
    volumes:
      - /var/lib/docker/containers:/var/lib/docker/containers:ro
      - /var/run/docker.sock:/var/run/docker.sock:ro
      - ./monitoring/promtail.yml:/etc/promtail/config.yml
    networks: [debate-network]
    deploy: { resources: { limits: { memory: 128M } } }

  tempo:
    image: grafana/tempo:latest
    container_name: debate-app-tempo
    volumes: [tempo_data:/var/tempo]
    networks: [debate-network]
    deploy: { resources: { limits: { memory: 256M } } }

volumes:
  prometheus_data:
  grafana_data:
  loki_data:
  tempo_data:
```

Toplam ek RAM: ~1.1 GB

### 3.4 Prometheus Scrape Config

Dosya: `monitoring/prometheus.yml`

```yaml
global:
  scrape_interval: 15s

scrape_configs:
  - job_name: 'api-gateway'
    metrics_path: '/actuator/prometheus'
    static_configs: [{ targets: ['api-gateway:8080'] }]

  - job_name: 'user-service'
    metrics_path: '/api/v1/actuator/prometheus'
    static_configs: [{ targets: ['user-service:8081'] }]

  - job_name: 'debate-service'
    metrics_path: '/api/v1/actuator/prometheus'
    static_configs: [{ targets: ['debate-service:8088'] }]

  - job_name: 'file-service'
    metrics_path: '/api/v1/actuator/prometheus'
    static_configs: [{ targets: ['file-service:8082'] }]
```

### 3.5 Grafana Alert Rules

| # | Alert | Severity | Metrik | Threshold |
|---|-------|----------|--------|-----------|
| 1 | Servis DOWN | Critical | Health check | 3 ardışık fail |
| 2 | Kafka consumer lag | Critical | `kafka_consumer_lag_records` | > 5000 |
| 3 | Debezium connector durdu | Critical | HTTP check | status ≠ RUNNING |
| 4 | DB connection pool tükeniyor | Warning | `hikaricp_connections_active` / max | > 90% |
| 5 | JVM heap %85+ | Warning | `jvm_memory_used_bytes` | > 85% heap max |
| 6 | Redis memory %80+ | Warning | `redis_memory_used_bytes` | > 80% max |
| 7 | API p99 > 2s | Warning | `http_server_requests_seconds` | p99 > 2s |
| 8 | Rate limit exceeded spike | Info | `rate_limit_exceeded_total` | > 100/min |
| 9 | Disk %90+ | Critical | Node exporter | > 90% |

Notification: Telegram bot veya Discord webhook.

### 3.6 DB Monitoring Exporters

`docker-compose.monitoring.yml`'e ekle:

| # | Exporter | Image | Target |
|---|----------|-------|--------|
| 1 | postgres_exporter | `prometheuscommunity/postgres-exporter` | postgres-user, postgres-debate, postgres-file |
| 2 | mongodb_exporter | `percona/mongodb_exporter` | mongodb |
| 3 | redis_exporter | `oliver006/redis_exporter` | redis |
| 4 | kafka_exporter | `danielqsj/kafka-exporter` | kafka:9092 |

PostgreSQL `shared_preload_libraries=pg_stat_statements` ekle (mevcut `command`'a):

```yaml
postgres-debate:
  command: >
    postgres
    -c wal_level=logical
    -c max_wal_senders=4
    -c max_replication_slots=4
    -c shared_preload_libraries=pg_stat_statements
    -c pg_stat_statements.track=all
```

---

## Faz 4: R2 Migration (Öncelik: YÜKSEK) — `feature/prod-docker-infra`

| # | İşlem | Detay |
|---|-------|-------|
| 1 | Cloudflare R2 bucket oluştur | `debate-app-files`, `debate-app-profiles` |
| 2 | R2 API token oluştur | Cloudflare Dashboard → R2 → Manage R2 API Tokens → Create |
| 3 | Coolify env güncelle | Aşağıdaki env'leri gir |
| 4 | MinIO container'ı kaldır | `docker-compose.prod.yml`'de `profiles: [dev]` (Faz 2.1'de yapıldı) |

**R2 Environment Variables:**

```
STORAGE_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com
STORAGE_PRESIGN_ENDPOINT=
STORAGE_ACCESS_KEY=<r2-access-key-id>
STORAGE_SECRET_KEY=<r2-secret-access-key>
STORAGE_DEBATE_BUCKET=debate-app-files
STORAGE_PROFILES_BUCKET=debate-app-profiles
STORAGE_REGION=auto
STORAGE_PATH_STYLE=false
STORAGE_AUTO_CREATE=false
```

---

## Faz 5: Domain & Cloudflare (Öncelik: YÜKSEK) — ❌ Branch gerekmez

### 5.1 DNS Kayıtları

| Subdomain | Hedef | Tür |
|-----------|-------|-----|
| `api.debate.app` | Coolify → api-gateway:8080 | A / CNAME (Proxied) |
| `grafana.debate.app` | Grafana container | A / CNAME (Proxied) |
| `ws.debate.app` | api-gateway:8080 (WebSocket) | A / CNAME (Proxied) |

### 5.2 SSL

Cloudflare Dashboard → SSL/TLS → Mode: **Full (Strict)**

### 5.3 Cloudflare Rules

| # | Kural | Tür | Hedef |
|---|-------|-----|-------|
| 1 | `/actuator/*` → Block | Firewall Rule | `api.debate.app` |
| 2 | `/swagger-ui/*` → IP whitelist | Access Rule | `api.debate.app` |
| 3 | `/api/v1/auth/*` → Rate limit 20/dk | Rate Limiting | `api.debate.app` |
| 4 | `grafana.debate.app` → Cloudflare Access (SSO/email) | Access Policy | Zero Trust |

### 5.4 Cache Bypass

Cloudflare Page Rule:

```
api.debate.app/*
  Cache Level: Bypass
  Disable Performance
```

---

## Faz 6: Kafka & Debezium Prod Config (Öncelik: ORTA) — `feature/prod-kafka-config`

| # | İşlem | Dosya / Yer |
|---|-------|-------------|
| 1 | `KAFKA_AUTO_CREATE_TOPICS_ENABLE: "false"` | `docker-compose.prod.yml` → kafka environment |
| 2 | `KAFKA_LOG_RETENTION_HOURS: 168` | `docker-compose.prod.yml` → kafka environment |
| 3 | `file.events.DLT` topic ekle | `debate-service/.../kafka/config/TopicConfig.java` |
| 4 | `deploy-connectors.sh` env substitution | `scripts/deploy-connectors.sh` (Faz 1.5'te yapıldı) |

---

## Faz 7: Swagger (Öncelik: ORTA) — `feature/prod-observability`

### 7.1 OpenAPI SecurityScheme Ekle

Her servisin `BeanConfig.java`'sına ekle:

| Dosya | Servis |
|-------|--------|
| `user-service/.../config/BeanConfig.java` | user-service |
| `debate-service/.../config/BeanConfig.java` | debate-service |
| `file-service/.../config/BeanConfig.java` | file-service |

Eklenecek bean:

```java
@Bean
public OpenAPI customOpenAPI() {
    return new OpenAPI()
            .addSecurityItem(new SecurityRequirement().addList("Bearer Auth"))
            .components(new Components()
                    .addSecuritySchemes("Bearer Auth",
                            new SecurityScheme()
                                    .type(SecurityScheme.Type.HTTP)
                                    .scheme("bearer")
                                    .bearerFormat("JWT")
                                    .in(SecurityScheme.In.HEADER)
                                    .name("Authorization")));
}
```

### 7.2 Prod Toggle

`config-server/.../configs/application.yml` (shared):

```yaml
springdoc:
  api-docs:
    enabled: ${SWAGGER_ENABLED:false}
  swagger-ui:
    enabled: ${SWAGGER_ENABLED:false}
```

Coolify env: Dev'de `SWAGGER_ENABLED=true`, Prod'da `false` (veya kalsın default).

---

## Faz 8: Prod Profile & Config (Öncelik: KRİTİK) — `feature/prod-docker-infra`

### 8.1 Config Dosyaları

Base config'ler prod-ready yapıldı. Sadece 2 servis için prod override dosyası var:

| Dosya | İçerik |
|-------|--------|
| `user-service-prod.yml` | Resend mail config (host, port, auth) |
| `api-gateway-prod.yml` | CORS origins + swagger toggle |

**Silinen dosyalar** (base artık prod-ready):
- ~~`application-prod.yml`~~ → Redis password + mongo URI base'de
- ~~`debate-service-prod.yml`~~ → DB credentials base ile aynı env var
- ~~`file-service-prod.yml`~~ → DB credentials base ile aynı env var
- ~~`eureka-server-prod.yml`~~ → self-preservation base'de env-driven

**Base config değişiklikleri:**
- `application.yml`: MongoDB auth URI, Redis password
- `user-service.yml`: Mail env-driven, LOG_LEVEL env
- `debate-service.yml`: Mail env-driven, LOG_LEVEL env
- `file-service.yml`: LOG_LEVEL env
- `eureka-server.yml`: EUREKA_SELF_PRESERVATION, EUREKA_EVICTION_INTERVAL env

### 8.2 Dockerfile Güncelleme

Her servis Dockerfile'ında:

```dockerfile
ENV SPRING_PROFILES_ACTIVE=prod
```

Veya Coolify env: `SPRING_PROFILES_ACTIVE=prod`

---

## Faz 9: Email Service — Resend (Öncelik: ORTA) — `feature/prod-docker-infra`

| # | İşlem | Detay |
|---|-------|-------|
| 1 | Resend hesabı aç | https://resend.com |
| 2 | API key al | Resend Dashboard → API Keys → Create |
| 3 | DNS record'ları ekle | Resend Dashboard → Domains → Add → SPF, DKIM, DMARC TXT record'ları |
| 4 | Coolify env güncelle | `MAIL_HOST=smtp.resend.com`, `MAIL_PORT=465`, `MAIL_USERNAME=resend`, `MAIL_PASSWORD=<api-key>` |

Config Faz 8.1'de `user-service-prod.yml`'de hazır.

---

## Faz 10: Maliyet Planı (Öncelik: BİLGİ) — ❌ Branch gerekmez

### Aylık Sabit Maliyetler

| Kale | Seçenek | Fiyat |
|------|---------|-------|
| Domain | Namecheap / Cloudflare Registrar | ~$1/ay |
| VPS (Ana) | Hetzner CAX21 ARM64 (4 vCPU / 8 GB) | ~€10/ay |
| Cloudflare | Free plan | $0 |
| Cloudflare R2 | 10 GB ücretsiz | ~$0-2/ay |
| Email (Resend) | 100/gün ücretsiz | $0 |
| **MVP Toplamı** | | **~$12/ay** |

### VPS RAM Dağılımı

| Bileşen | RAM Limit |
|---------|-----------|
| PostgreSQL ×3 | 1.5 GB |
| MongoDB | 512 MB |
| Redis | 256 MB |
| Kafka + Zookeeper | 1024 MB |
| Kafka Connect | 512 MB |
| Config + Eureka | 512 MB |
| API Gateway | 384 MB |
| User Service | 384 MB |
| Debate Service | 512 MB |
| File Service | 256 MB |
| Monitoring Stack | 1152 MB |
| **Toplam Limit** | **~6.5 GB** |
| OS + Coolify + Buffer | ~1.5 GB |
| **Toplam Gerekli** | **~8 GB** |

---

## Uygulama Sırası

```
Faz 1: Security Hardening (1-3 gün)
    ├── 1.1 Secret rotation
    ├── 1.2 DB user separation
    ├── 1.3 MongoDB auth
    ├── 1.4 Redis password
    ├── 1.5 Debezium env substitution
    └── 1.6 CORS cleanup
         ↓
Faz 2: Docker & Networking (1-2 gün)
    ├── 2.1 docker-compose.prod.yml
    ├── 2.2 Resource limits
    ├── 2.3 Health checks
    └── 2.4 ARM fix
         ↓
Faz 8: Prod Profile & Config (1-2 gün)
    ├── 8.1 Prod config dosyaları
    └── 8.2 Dockerfile SPRING_PROFILES_ACTIVE
         ↓
    ┌──────────────┬──────────────┬──────────────┐
    ↓              ↓              ↓              ↓
Faz 5: Domain  Faz 4: R2    Faz 6: Kafka   Faz 9: Email
(1 gün)        (0.5 gün)     (1 gün)        (0.5 gün)
    ↓              ↓              ↓              ↓
    └──────────────┴──────────────┴──────────────┘
                         ↓
               Faz 3: Observability (3-5 gün)
                         ↓
               Faz 7: Swagger (0.5 gün)
```

**Production-ready:** Faz 1 + 2 + 8 + 5 + 4 tamamlandığında deploy yapılabilir.
**Full observability:** Faz 3 ek 3-5 gün.
**Toplam tahmini:** 2-3 hafta (tek geliştirici, part-time).

---

## Deploy Öncesi Checklist

### Kritik (Deploy engel)

- [ ] Tüm secret'lar `openssl rand -base64 64` ile yeniden üretilmiş
- [ ] PostgreSQL dedicated user'lar oluşturulmuş (`user_svc`, `debate_svc`, `file_svc`, `debezium`)
- [x] MongoDB authentication aktif ✅ (docker-compose.prod.yml)
- [x] Redis password koruması eklendi ✅ (docker-compose.prod.yml)
- [x] CORS wildcard → config-driven origins ✅ (code done, env set needed)
- [x] `CorsConfig.java` silindi, tek yerden yönetim ✅
- [x] `docker-compose.prod.yml` oluşturuldu ✅
- [x] Sadece api-gateway port expose ✅
- [x] Resource limits tanımlı ✅
- [x] Health checks tamamlanmış ✅
- [x] Prod profile config dosyaları oluşturuldu ✅
- [x] Debezium connector credential'ları env'den geliyor ✅

### Yüksek (Deploy sonrası ilk hafta)

- [ ] Domain + Cloudflare DNS aktif
- [ ] SSL Full Strict aktif
- [ ] R2 bucket + env variables
- [x] Kafka `auto.create.topics.enable=false` ✅ (docker-compose.prod.yml)
- [ ] `file.events.DLT` topic tanımlı
- [ ] Email service (Resend) aktif
- [ ] Swagger prod'da kapalı (`SWAGGER_ENABLED=false`)

### Orta (İlk ay)

- [ ] Prometheus + Grafana kurulu
- [ ] JVM, DB, Redis, Kafka metrikleri toplanıyor
- [ ] Loki log aggregation aktif
- [ ] Alerting (Telegram/Discord) aktif
- [ ] Grafana dashboard'ları oluşturulmuş

### Düşük (Gelecek)

- [ ] Distributed tracing (Tempo + OpenTelemetry agent)
- [ ] `pg_stat_statements` aktif, slow query monitoring
- [ ] MongoDB profiler aktif (`slowms: 100`)
- [ ] Livekit planlama
- [ ] KRaft migration

---

## Implementation Log

### `feature/prod-docker-infra` — Faz 1 + 2 + 6 + 8 ✅

**Durum:** Tamamlandı

**Yaklaşım:** Base = prod-ready. Credentials env'den. Minimal prod override.

**Docker değişiklikleri:**

| # | Değişiklik | Dosya |
|---|-----------|-------|
| 1 | Zookeeper kaldırıldı → Kafka KRaft mode | `docker-compose.yml` |
| 2 | MongoDB auth eklendi | `docker-compose.yml` |
| 3 | Redis password eklendi | `docker-compose.yml` |
| 4 | kafka-ui, minio, mail-dev → `profiles: [dev]` | `docker-compose.yml` |
| 5 | Per-service DB env vars | `docker-compose.yml` |
| 6 | debate-service MONGO/REDIS env eklendi | `docker-compose.yml` |
| 7 | `docker-compose.prod.yml` sadeleştirildi | `docker-compose.prod.yml` |

**Config değişiklikleri:**

| # | Değişiklik | Dosya |
|---|-----------|-------|
| 1 | MongoDB auth URI, Redis password | `application.yml` |
| 2 | Mail env-driven, LOG_LEVEL env | `user-service.yml` |
| 3 | Mail env-driven, LOG_LEVEL env | `debate-service.yml` |
| 4 | LOG_LEVEL env | `file-service.yml` |
| 5 | EUREKA_SELF_PRESERVATION, EVICTION_INTERVAL env | `eureka-server.yml` |
| 6 | Per-service DB credentials | `user/debate/file-service.yml` |

**Silinen prod dosyaları (4):**
- `application-prod.yml`, `debate-service-prod.yml`, `file-service-prod.yml`, `eureka-server-prod.yml`

**Kalan prod dosyaları (2):**
- `user-service-prod.yml` (Resend mail), `api-gateway-prod.yml` (CORS + swagger)

**Code değişiklikleri (security-hardening branch'inden):**

| # | Değişiklik | Dosya |
|---|-----------|-------|
| 1 | Debezium env substitution | 3 JSON + deploy script |
| 2 | CORS cleanup | CorsConfig silindi, SecurityConfig config-driven |
| 3 | WebSocket config-driven origin | WebSocketConfig.java |
| 4 | Dockerfile SPRING_PROFILES_ACTIVE=prod | 6 Dockerfile |

**Ops task'ler (deploy sırasında yapılacak):**
- [ ] Secret rotation: `openssl rand -base64 64` ile JWT_SECRET, GATEWAY_SECRET, tüm DB/Redis/Mongo şifreleri
- [ ] PostgreSQL'de `user_svc`, `debate_svc`, `file_svc`, `debezium` user oluştur
