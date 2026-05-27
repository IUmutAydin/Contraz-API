# PROD-AGENTS.md — Production Readiness Guide

> Debate App production deployment rehberi. ARM VPS + Coolify hedefi.
> Kod tabanı analizi: 27 Mayıs 2026
> **Bu bir rehberdir — uygulanması gereken adımların detaylı planıdır.**

---

## Genel Değerlendirme

| Alan | Mevcut Durum | Prod Hazırlık |
|------|-------------|---------------|
| Secrets | `.env` + env var pattern doğru, ama değerler zayıf | 🟡 Orta |
| CORS | Wildcard `*`, duplicate tanım | 🔴 Kritik |
| Docker Networking | Tüm portlar expose, resource limit yok | 🔴 Kritik |
| ARM Compatibility | Çoğu image uyumlu, 2 şüpheli | 🟡 Orta |
| Observability | Sıfır — metrics, tracing, logging yok | 🔴 Kritik |
| Kafka/Debezium | Çalışıyor ama prod config eksik | 🟡 Orta |
| R2 Migration | S3Config R2-ready, minimal değişiklik | 🟢 İyi |
| API Gateway | JWT, rate limit, routing mevcut | 🟢 İyi |
| Health Checks | Çoğu servisde var, bazıları eksik | 🟡 Orta |
| Swagger | Public, auth yok, kapatma mekanizması yok | 🟡 Orta |
| Prod Profile | Hiç yok — `application-prod.yml` mevcut değil | 🔴 Kritik |

---

## Faz 1: Security Hardening (Öncelik: KRİTİK)

### 1.1 Secrets Management

**Mevcut Durum:**

| Secret | Konum | Değer | Risk |
|--------|-------|-------|------|
| `JWT_SECRET` | `.env` | `u+qgOC7/7sHM+Ogi/g7Jl42YHAqB7ZXKhr56E5SE654=` | Yüksek — base64 şifresi kolay |
| `GATEWAY_SECRET` | `.env` | `gw-secret-2026-debate-app-internal` | Yüksek — tahmin edilebilir |
| `POSTGRES_PASSWORD` | `.env` | `1234` | Kritik — 3 DB'yi koruyor |
| `MINIO_ROOT_PASSWORD` | `.env` | `minioadmin123` | Yüksek |
| `STORAGE_SECRET_KEY` | `.env` | `minioadmin123` | Yüksek |
| Debezium DB credentials | `debezium/register-*-connector.json` | `admin` / `1234` hardcoded | Kritik — repo'da açık metin |

**Pozitif bulgular:**
- `.env` dosyası `.gitignore`'da — repo'ya commit edilmiyor ✅
- Config-server `configs/application.yml` değerleri `${PLACEHOLDER}` pattern'i ile env'den çekiyor ✅
- Dockerfile'larda secret yok, tümü runtime env ✅

**Yapılması gerekenler:**

| # | İşlem | Tahmini Çaba | Bağımlılık |
|---|-------|-------------|------------|
| 1 | **Tüm secret'ları yeniden üret** — `openssl rand -base64 64` ile JWT_SECRET (min 256-bit), GATEWAY_SECRET, DB password'leri | S | Yok |
| 2 | **Debezium connector JSON'larında hardcoded credential'ları `${ENV_VAR}` yap** — deploy script'inde env substitution | S | #1 |
| 3 | **PostgreSQL dedicated user'lar oluştur** — her servis için ayrı user: `user_svc` (user_db), `debate_svc` (debate_db), `file_svc` (file_db). Debezium için `debezium` replication user. `admin` kullanmayı bırak | M | #1 |
| 4 | **MongoDB authentication aktive et** — şuan auth yok (no `--auth` flag) | S | #1 |
| 5 | **Redis password koruması ekle** — `redis-stack-server` şuan password gerektirmiyor | S | #1 |
| 6 | **Coolify environment variables kullan** — Coolify UI'dan secret'ları gir. `.env` dosyası production'da olmayacak | S | Coolify kurulumu |
| 7 | **R2 Access Key / Secret Key oluştur** — Cloudflare dashboard'dan. MinIO credential'ları replace et | S | R2 hesabı |

**Coolify Secrets Stratejisi:**

```
Coolify (tek kişi/ekip için en pragmatik yaklaşım):
├── Coolify UI → Environment Variables (encrypted at rest)
├── Docker Compose env_file directive ile Coolify env'ini inject et
├── HashiCorp Vault → OVERKILL tek geliştirici için
└── Seçenek: Docker Secrets (Swarm mode gerekir — Coolify default compose)
```

**Neden Coolify env yeterli:** Tek geliştirici/küçük ekip senaryosunda Vault operational overhead getirir. Coolify env'leri encrypted at rest saklar, UI'dan yönetilir, rollback destekler. Vault ancak 3+ kişilik ekipte veya compliance gereksiniminde gerekir.

**Debezium Credential Fix:**

Connector JSON'ları runtime'da `curl` ile POST edildiği için, `deploy-connectors.sh` script'inde env substitution yapılabilir:
```bash
sed -e "s/\${DB_USER}/${DEBEZIUM_DB_USER}/" \
    -e "s/\${DB_PASSWORD}/${DEBEZIUM_DB_PASSWORD}/" \
    debezium/register-debate-outbox-connector.json | curl -X POST ...
```

---

### 1.2 CORS & Security Hardening

**Mevcut Durum:**

İki yerde duplicate CORS tanımı mevcut:

1. **`api-gateway/.../config/CorsConfig.java`** — `CorsWebFilter` bean, wildcard origins
2. **`api-gateway/.../config/SecurityConfig.java`** — `corsConfigurationSource()` metodu, aynı wildcard config

Ayrıca:
- **Downstream servisler** (user, debate, file) CORS'u disable ediyor ✅ — Doğru yaklaşım
- **WebSocket** — `setAllowedOriginPatterns("*")` — wildcard

**Mobile App CORS Stratejisi:**

| Client Türü | CORS Tabi mi? | Açıklama |
|-------------|---------------|----------|
| iOS native (URLSession) | HAYIR | Browser değil, CORS header kontrol etmez |
| Android native (OkHttp/Retrofit) | HAYIR | Browser değil, CORS header kontrol etmez |
| React Native (fetch/XMLHttpRequest) | HAYIR | Native bridge üzerinden, CORS yok |
| Flutter (dart:io HttpClient) | HAYIR | Native HTTP client, CORS yok |
| WebView içinden API çağrısı | EVET | Browser engine, CORS kontrol eder |
| Web dashboard (gelecekte) | EVET | Browser, CORS kontrol eder |

**Sonuç:** Native mobile app tek client ise CORS policy neredeyse irrelevant. Ama gelecekte web dashboard ihtimali ve WebSocket SockJS fallback için CORS'u düzgün yapılandırmak şart.

**Yapılması gerekenler:**

| # | İşlem | Dosya | Çaba |
|---|-------|-------|------|
| 1 | **CorsConfig.java'yı sil** — tek yerden yönetim | `api-gateway/.../config/CorsConfig.java` | S |
| 2 | **SecurityConfig.java'daki CORS'u güncelle** — wildcard yerine config-driven origins | `api-gateway/.../config/SecurityConfig.java` | S |
| 3 | **CORS origins'i environment variable yap** — `CORS_ALLOWED_ORIGINS` env var, config-server'dan oku | `configs/api-gateway.yml` | S |
| 4 | **WebSocket CORS'u güncelle** — `setAllowedOriginPatterns(List.of(allowedOrigins))` | `debate-service/.../config/WebSocketConfig.java` | S |
| 5 | **Rate limit değerlerini mobile için ayarla** — mobile polling'ler daha sık olabilir | `configs/api-gateway.yml` rate-limit bölümü | S |

**Önerilen CORS Config (config-server):**

```yaml
# configs/api-gateway.yml
cors:
  allowed-origins: ${CORS_ALLOWED_ORIGINS:http://localhost:3000,http://localhost:5173}
  allowed-methods: GET,POST,PUT,PATCH,DELETE,OPTIONS
  allowed-headers: "*"
  allow-credentials: true
```

Prod'da `CORS_ALLOWED_ORIGINS` env'ine: `https://app.debate.app,https://debate.app` yazılır. Mobile native client'lar CORS'a tabi olmadığı için bu sadece web dashboard ve WebView için geçerli olur.

---

### 1.3 Database User Separation

**Mevcut Durum:**
- Tüm 3 PostgreSQL DB'si aynı `admin`/`1234` credential'ını kullanıyor
- Config dosyalarında `username: ${POSTGRES_USER}` → tek env var, tüm servislerde aynı

**Yapılması gerekenler:**

```sql
-- Her DB için ayrı user
CREATE USER user_svc WITH PASSWORD '{strong-password-1}';
GRANT ALL PRIVILEGES ON DATABASE user_db TO user_svc;

CREATE USER debate_svc WITH PASSWORD '{strong-password-2}';
CREATE USER file_svc WITH PASSWORD '{strong-password-3}';

-- Debezium replication user
CREATE USER debezium WITH REPLICATION PASSWORD '{strong-debezium-password}';
GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
```

**Env variables:**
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

**Çaba:** M — Flyway migration + env var refactoring

---

## Faz 2: Docker & Networking (Öncelik: KRİTİK)

### 2.1 Port Exposure

**Mevcut Durum:**

`docker-compose.yml`'de tüm servisler host port expose ediyor:

| Servis | Port | Prod'da Gerekli mi? |
|--------|------|---------------------|
| `api-gateway` | 8080:8080 | ✅ TEK giriş noktası |
| `postgres-user` | 5432:5432 | ❌ Sadece Internal |
| `postgres-debate` | 5433:5432 | ❌ Sadece Internal |
| `postgres-file` | 5434:5432 | ❌ Sadece Internal |
| `mongodb` | 27017:27017 | ❌ Sadece Internal |
| `redis` | 6379:6379 | ❌ Sadece Internal |
| `kafka` | 9092, 29092 | ❌ Sadece Internal |
| `kafka-connect` | 8083:8083 | ❌ Sadece Internal |
| `kafka-ui` (AKHQ) | 8084:8080 | ❌ Admin tool, prod'da kaldır |
| `eureka-server` | 8761:8761 | ❌ Sadece Internal |
| `minio` | 9000, 9001 | ❌ R2'ye geçince kaldır |
| `mail-dev` | 1080, 1025 | ❌ Prod'da kullanılmayacak |

**Yapılması gerekenler:**

**`docker-compose.prod.yml` oluştur** (overlay pattern):

```yaml
# docker-compose.prod.yml — Coolify tarafından docker-compose.yml ile birleştirilir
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
  kafka-connect:
    ports: !override []
  kafka-ui:
    profiles:
      - dev     # Prod'da çalıştırma
  eureka-server:
    ports: !override []
  minio:
    profiles:
      - dev     # R2'ye geçince kaldır
  mail-dev:
    profiles:
      - dev     # Prod'da kullanılmayacak
  api-gateway:
    ports:
      - "8080:8080"   # TEK expose edilen port
```

---

### 2.2 Resource Limits

**Mevcut Durum:** Hiçbir serviste `deploy.resources` tanımı yok.

**Önerilen Kaynak Limitleri (8 GB RAM ARM VPS için):**

```yaml
services:
  postgres-user:
    deploy:
      resources:
        limits: { memory: 512M }
        reservations: { memory: 256M }
  postgres-debate:
    deploy:
      resources:
        limits: { memory: 768M }
        reservations: { memory: 384M }
  postgres-file:
    deploy:
      resources:
        limits: { memory: 256M }
        reservations: { memory: 128M }
  mongodb:
    deploy:
      resources:
        limits: { memory: 512M }
        reservations: { memory: 256M }
  redis:
    deploy:
      resources:
        limits: { memory: 256M }
        reservations: { memory: 128M }
  zookeeper:
    deploy:
      resources:
        limits: { memory: 256M }
  kafka:
    deploy:
      resources:
        limits: { memory: 768M }
        reservations: { memory: 512M }
  kafka-connect:
    deploy:
      resources:
        limits: { memory: 512M }
  config-server:
    deploy:
      resources:
        limits: { memory: 256M }
  eureka-server:
    deploy:
      resources:
        limits: { memory: 256M }
  api-gateway:
    deploy:
      resources:
        limits: { memory: 384M }
  user-service:
    deploy:
      resources:
        limits: { memory: 384M }
  debate-service:
    deploy:
      resources:
        limits: { memory: 512M }
  file-service:
    deploy:
      resources:
        limits: { memory: 256M }
```

**Toplam RAM tahmini:** ~5.5 GB limit'ler ile. 8 GB VPS'te OS + Coolify + buffer ile uygundur. 16 GB tercih edilir.

---

### 2.3 Health Check Standardizasyonu

**Mevcut Durum:**

| Servis | Health Check | Durum |
|--------|-------------|-------|
| postgres-* | `pg_isready` | ✅ |
| mongodb | `mongosh --eval ping` | ✅ |
| redis | `redis-cli ping` | ✅ |
| kafka-connect | `curl localhost:8083` | ✅ |
| config-server | `wget actuator/health` | ✅ |
| eureka-server | `wget actuator/health` | ✅ |
| file-service | `curl actuator/health` | ✅ |
| minio | `mc ready local` | ✅ |
| zookeeper | **YOK** | ❌ |
| kafka | **YOK** | ❌ |
| api-gateway | **YOK** | ❌ |
| user-service | **YOK** | ❌ |
| debate-service | **YOK** | ❌ |

**Eksik health check'ler eklenmeli:**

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

**Not:** Alpine-based Dockerfile'lar `curl` içermiyor. `wget` Alpine'da mevcut.

---

### 2.4 ARM Compatibility

**Image Bazında ARM64 Desteği:**

| Image | ARM64 Desteği | Not |
|-------|--------------|-----|
| `eclipse-temurin:21-*-alpine` | ✅ Resmi multi-arch | Tüm uygulama servisleri |
| `postgres:17-alpine` | ✅ Resmi multi-arch | |
| `mongo:7.0` | ✅ Resmi multi-arch | |
| `redis/redis-stack-server:7.4.0-v2` | ✅ Multi-arch | |
| `confluentinc/cp-kafka:7.6.1` | ✅ Multi-arch | |
| `confluentinc/cp-zookeeper:7.6.1` | ✅ Multi-arch | |
| `debezium/connect:2.7.3.Final` | ✅ Multi-arch (2.x) | |
| `maildev/maildev` | ⚠️ **ARM64 build yok** | Prod'da kaldırılacak. Dev'de `--platform linux/amd64` QEMU. Alternatif: `axllent/mailpit` |
| `minio/minio:latest` | ✅ Multi-arch | |
| `tchiotludo/akhq:latest` | ⚠️ **Değişken** | Prod'da kaldırılacak |

**Multi-Platform Build Stratejisi:**

Coolify, Docker Compose tabanlı deployment için image'leri VPS üzerinde build eder. Tüm custom Dockerfile'lar `eclipse-temurin:21-*-alpine` kullanıyor → ARM64 native build ✅.

---

### 2.5 Coolify Networking

**Prod Coolify Network Yapısı:**

```
Internet → Cloudflare CDN → Coolify (Traefik) → api-gateway:8080
                                                  ↓
                                          debate-network (internal)
                              ┌──────────────┼──────────────┐
                          user-service  debate-service  file-service
                              ↓             ↓  ↓  ↓           ↓
                          postgres-user  PG  Mongo Redis  postgres-file
                          kafka:9092 ←→ kafka-connect → Debezium → PG
```

**Coolify Konfigürasyonu:**

1. Coolify proje oluştur → "Debate App"
2. Docker Compose source olarak git repo veya local path
3. Coolify otomatik Traefik reverse proxy yapılandırır
4. `api-gateway` service'ine domain bağla: `api.debate.app`
5. Internal servisler internet'e açık değil
6. Coolify environment variables ile `.env` yönetimi

---

## Faz 3: Observability (Öncelik: YÜKSEK)

### 3.1 Uygulama Observability

**Mevcut Durum:**
- Actuator: sadece `health`, `info` expose edilmiş
- Micrometer/Prometheus: dependency yok
- Distributed Tracing: hiçbir yapılandırma yok
- Centralized Logging: yok — her container stdout'a yazar

**Önerilen Stack (Grafana LGTM — tek geliştirici için pragmatik):**

| Araç | Amaç | Neden |
|------|------|-------|
| **Prometheus + Grafana** | Metrics collection & visualization | De facto standard, self-hosted, lightweight |
| **Loki** | Log aggregation | Grafana entegrasyonu, Elasticsearch'e göre ~10x az RAM |
| **Tempo** | Distributed tracing | Grafana stack ile uyumlu, Jaeger'dan daha az kaynak |
| **cAdvisor** | Container metrics | Docker container monitoring, Prometheus exporter |

**Neden Grafana Stack (LGTM):** Tek geliştirici senaryosunda ayrı araçlar yönetmek zor. Grafana tek panele metrics + logs + traces koyar. Loki Elasticsearch'ten çok daha az RAM kullanır (indexing yapmaz). Tempo Jaeger'dan lightweight'tır.

#### 3.1.1 Prometheus Metrics

**Yapılması gerekenler:**

| # | İşlem | Dosya |
|---|-------|------|
| 1 | `micrometer-registry-prometheus` dependency ekle | Tüm servis `pom.xml` |
| 2 | Actuator expose güncelle: `health,info,prometheus,metrics` | Config-server tüm config dosyaları |
| 3 | JVM metrics: HikariCP pool, GC, memory, thread | Otomatik — Micrometer |
| 4 | Custom business metrics tanımla | Service bazlı |
| 5 | Prometheus scrape config | `prometheus.yml` |

**Config-server güncellemesi (tüm servisler için):**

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
    export:
      prometheus:
        enabled: true
```

**İzlenmesi Gereken Metrikler:**

| Metrik | Kaynak | Alert Threshold |
|--------|--------|----------------|
| `jvm_memory_used_bytes` | Micrometer JVM | > 85% max |
| `hikaricp_connections_active` | HikariCP | > 90% pool |
| `http_server_requests_seconds` | Spring MVC/WebFlux | p99 > 2s |
| `kafka_consumer_lag_records` | Kafka consumer | > 1000 |
| `redis_command_latency` | Lettuce micrometer | p99 > 50ms |
| `system_cpu_usage` | Micrometer System | > 80% |
| `disk_total_bytes` / `disk_free_bytes` | Micrometer Disk | > 90% used |
| `rate_limit_exceeded_total` | Custom (gateway) | Spike alert |

**Çaba:** L — Dependency ekleme + config + Prometheus kurulumu + Grafana dashboard'ları

#### 3.1.2 Distributed Tracing

**Önerilen:** Grafana Tempo + OpenTelemetry Java agent

**Kurulum:**
1. `opentelemetry-javaagent.jar` Dockerfile'a ekle (volume mount veya download)
2. JVM argument: `-javaagent:/app/opentelemetry-javaagent.jar`
3. Env vars: `OTEL_EXPORTER_OTLP_ENDPOINT=http://tempo:4317`, `OTEL_SERVICE_NAME=debate-service`
4. Tempo Docker container (Loki ile aynı Grafana)

**Neden Java Agent:** Spring Cloud zaten trace propagation yapıyor. Agent-based approach kod değişikliği gerektirmez.

#### 3.1.3 Centralized Logging (Loki)

**Yapısı:**

```
Tüm servisler → stdout (JSON format)
    ↓
Promtail (Docker logging driver veya container)
    ↓
Loki (storage)
    ↓
Grafana (query & visualize)
```

**Log format standardizasyonu (config-server shared):**

```yaml
logging:
  pattern:
    console: '{"time":"%d","level":"%p","service":"${spring.application.name}","trace":"%X{traceId:-}","span":"%X{spanId:-}","logger":"%c","msg":"%m"}%n'
```

#### 3.1.4 Docker Compose Observability Stack

```yaml
# docker-compose.monitoring.yml
services:
  prometheus:
    image: prom/prometheus:latest
    container_name: debate-app-prometheus
    volumes:
      - ./monitoring/prometheus.yml:/etc/prometheus/prometheus.yml
      - prometheus_data:/prometheus
    networks:
      - debate-network
    deploy:
      resources:
        limits: { memory: 256M }

  grafana:
    image: grafana/grafana:latest
    container_name: debate-app-grafana
    ports:
      - "3000:3000"
    volumes:
      - grafana_data:/var/lib/grafana
    networks:
      - debate-network
    deploy:
      resources:
        limits: { memory: 256M }

  loki:
    image: grafana/loki:latest
    container_name: debate-app-loki
    volumes:
      - loki_data:/loki
    networks:
      - debate-network
    deploy:
      resources:
        limits: { memory: 256M }

  promtail:
    image: grafana/promtail:latest
    container_name: debate-app-promtail
    volumes:
      - /var/lib/docker/containers:/var/lib/docker/containers:ro
      - /var/run/docker.sock:/var/run/docker.sock:ro
      - ./monitoring/promtail.yml:/etc/promtail/config.yml
    networks:
      - debate-network
    deploy:
      resources:
        limits: { memory: 128M }

  tempo:
    image: grafana/tempo:latest
    container_name: debate-app-tempo
    volumes:
      - tempo_data:/var/tempo
    networks:
      - debate-network
    deploy:
      resources:
        limits: { memory: 256M }

volumes:
  prometheus_data:
  grafana_data:
  loki_data:
  tempo_data:
```

**Toplam ek RAM:** ~1.1 GB (limit'ler ile). 8 GB VPS'te tight ama çalışır. 16 GB tercih edilir.

---

### 3.2 Database Observability

#### 3.2.1 PostgreSQL Monitoring

| # | İşlem | Açıklama |
|---|-------|----------|
| 1 | `pg_stat_statements` extension aktive et | Her DB için: `CREATE EXTENSION IF NOT EXISTS pg_stat_statements` |
| 2 | `postgres_exporter` container ekle | `prometheuscommunity/postgres-exporter` — multi-target |
| 3 | Key metrikler | `pg_stat_activity` (connections), `pg_stat_statements` (slow queries), `pg_stat_user_tables` (dead tuples), replication lag |

**PostgreSQL config:**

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

**Alert thresholds:**
- Active connections > 80% `max_connections` → Warning
- Dead tuples > 100k → Vacuum needed
- Replication slot lag > 100MB → Debezium sorun
- Query p99 > 500ms → Slow query alert

#### 3.2.2 MongoDB Monitoring

| # | İşlem |
|---|-------|
| 1 | `mongodb_exporter` container ekle (`percona/mongodb_exporter`) |
| 2 | Key metrikler: connection pool, query latency, document counts, oplog lag |
| 3 | MongoDB profiler: `db.setProfilingLevel(1, { slowms: 100 })` — 100ms'den yavaş sorgular |

#### 3.2.3 Redis Monitoring

| # | İşlem |
|---|-------|
| 1 | `redis_exporter` container ekle (`oliver006/redis_exporter`) |
| 2 | Key metrikler: connected clients, memory usage, hit/miss ratio, eviction, keyspace |
| 3 | Alert: memory > 80% maxmemory, eviction > 0 |

---

### 3.3 Kafka Observability

| # | İşlem |
|---|-------|
| 1 | `kafka_exporter` container ekle (`danielqsj/kafka-exporter`) |
| 2 | Consumer lag monitoring — en kritik metrik |
| 3 | Debezium connector status — `curl kafka-connect:8083/connectors/debate-outbox-connector/status` |
| 4 | Alert: consumer lag > 1000, connector not RUNNING |

---

### 3.4 Alerting Stratejisi

**Grafana Alert Rules (önem sırasına göre):**

| # | Alert | Severity | Metrik | Threshold |
|---|-------|----------|--------|-----------|
| 1 | Servis DOWN | Critical | Health check | 3 ardışık başarısız |
| 2 | Kafka consumer lag yüksek | Critical | `kafka_consumer_lag_records` | > 5000 |
| 3 | Debezium connector durdu | Critical | HTTP check | Status ≠ RUNNING |
| 4 | DB connection pool tükeniyor | Warning | `hikaricp_connections_active` / max | > 90% |
| 5 | JVM heap %85+ | Warning | `jvm_memory_used_bytes` | > 85% heap max |
| 6 | Redis memory %80+ | Warning | `redis_memory_used_bytes` | > 80% max |
| 7 | API response p99 > 2s | Warning | `http_server_requests_seconds` | p99 > 2s |
| 8 | Rate limit exceeded spike | Info | `rate_limit_exceeded_total` | > 100/min |
| 9 | Disk %90+ | Critical | Node exporter | > 90% |

**Notification Channel:** Telegram bot (tek geliştirici için en pragmatik) veya Discord webhook.

---

## Faz 4: R2 Migration (Öncelik: YÜKSEK)

### 4.1 Mevcut Durum

**`file-service` S3Config zaten R2-ready:**

- `S3Properties.java`: `presignEndpoint` alanı mevcut — R2 için ayrı presign URL endpoint'i
- `S3Config.java`: `s3Presigner()` bean'i `presignEndpoint`'i destekliyor
- `S3Service.java`: Presigned URL pattern (PUT/GET) — client-side upload
- `file-service.yml`: `presign-endpoint: ${STORAGE_PRESIGN_ENDPOINT:}` — env var ile configure edilebilir
- Path-style access configurable: `path-style-access: ${STORAGE_PATH_STYLE:true}`

**Değişmesi gerekenler:**

| # | İşlem | Dosya | Çaba |
|---|-------|-------|------|
| 1 | **Cloudflare R2 bucket oluştur** — `debate-app-files`, `debate-app-profiles` | Cloudflare Dashboard | S |
| 2 | **R2 API token oluştur** — Access Key ID + Secret Access Key | Cloudflare Dashboard | S |
| 3 | **Env variables güncelle** | Coolify env | S |
| 4 | **Path-style access → `false`** — R2 virtual-hosted style kullanır | `STORAGE_PATH_STYLE=false` | S |
| 5 | **Presign endpoint ayarla** — R2 S3 API endpoint'i | `STORAGE_PRESIGN_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com` | S |
| 6 | **MinIO container'ı kaldır** | `docker-compose.prod.yml` | S |
| 7 | **Auto-create buckets → `false`** | `STORAGE_AUTO_CREATE=false` | S |

**R2 Environment Variables:**

```bash
STORAGE_ENDPOINT=https://<account-id>.r2.cloudflarestorage.com
STORAGE_PRESIGN_ENDPOINT=    # Boş bırakılabilir = STORAGE_ENDPOINT kullanılır
STORAGE_ACCESS_KEY=<r2-access-key-id>
STORAGE_SECRET_KEY=<r2-secret-access-key>
STORAGE_DEBATE_BUCKET=debate-app-files
STORAGE_PROFILES_BUCKET=debate-app-profiles
STORAGE_REGION=auto
STORAGE_PATH_STYLE=false     # R2 virtual-hosted style
STORAGE_AUTO_CREATE=false    # R2 bucket'ları manual oluşturuldu
```

### 4.2 Presigned URL R2'de Nasıl Çalışır

```
1. Mobile app → POST /api/v1/files/debates → file-service
2. file-service → S3Presigner.generatePresignedUploadUrl() → R2 PUT URL
3. file-service → presigned URL'yi mobile app'e döndür
4. Mobile app → direkt R2'ye PUT yapar (file-service bypass)
5. Mobile app → POST /api/v1/files/debates/{fileId}/confirm → file-service
6. file-service → R2 HEAD Object ile dosyayı doğrular
7. Metadata → PostgreSQL (outbox event → Kafka → debate-service)
```

**R2 Presigned URL dikkat noktaları:**
- R2 S3 API tam uyumlu → `S3Presigner` değişiklik gerektirmeden çalışır
- Presigned URL'ler R2 public bucket gerektirmez — private bucket + presigned URL ile erişim
- Download URL'leri de presigned → TTL sonrası expire olur (900s config'li)

### 4.3 Cloudflare Workers ile Presigned URL Proxy (Opsiyonel)

**Neden gerekli olabilir:** R2 presigned URL'ler `<account-id>.r2.cloudflarestorage.com` domain'ine gider. Custom domain ile gitmesini isterseniz:

```
Seçenek A: Direct R2 endpoint (basit)
  Mobile app → <account-id>.r2.cloudflarestorage.com (presigned URL)

Seçenek B: Custom domain via R2 public bucket (download için)
  files.debate.app → R2 public bucket → sadece COMPLETED dosyalar

Seçenek C: Cloudflare Worker proxy (en güvenli)
  upload.debate.app → Worker → R2 PUT
  download.debate.app → Worker → R2 GET
```

**Öneri:** Faz 1'de Seçenek A ile başla. İhtiyaç olursa Worker proxy ekle.

---

## Faz 5: Domain & Cloudflare (Öncelik: YÜKSEK)

### 5.1 DNS Yapısı

```
debate.app                    → App (mobile web landing / marketing)
api.debate.app                → API Gateway (Coolify → api-gateway:8080)
files.debate.app              → R2 custom domain (opsiyonel)
grafana.debate.app            → Grafana dashboard (internal, SSO protected)
ws.debate.app                 → WebSocket endpoint (opsiyonel, Cloudflare WS desteği gerekli)
```

### 5.2 SSL/TLS Termination

**Akış:**

```
Mobile App → Cloudflare (SSL/TLS termination) → Coolify (Traefik) → api-gateway:8080
```

**Cloudflare SSL/TLS Mode:**

| Mod | Açıklama | Öneri |
|-----|----------|-------|
| Flexible | Cloudflare→Origin HTTP (şifresiz) | ❌ Güvenlik riski |
| Full | Cloudflare→Origin HTTPS (self-signed OK) | 🟡 Çalışır ama doğrulama yok |
| **Full (Strict)** | Cloudflare→Origin HTTPS (valid cert) | ✅ **Önerilen** |

**Full (Strict) için:**
1. Coolify/Traefik'e Let's Encrypt certificate yükle (otomatik)
2. Cloudflare origin certificate de kullanılabilir
3. Cloudflare → Traefik arası encryption garantili

**Neden Full Strict:** API authentication token'ları (JWT) transport ediliyor. Flexible modda Cloudflare→Origin arası şifresiz olur. Full Strict ile uçtan uca encryption garanti.

### 5.3 Cloudflare Protection

**Cloudflare Plan Önerisi:**

| Özellik | Free | Pro ($20/ay) | Business ($200/ay) |
|---------|------|--------------|---------------------|
| DDoS Protection | ✅ L3/L4/L7 | ✅ Enhanced | ✅ Advanced |
| WAF | ❌ | ✅ | ✅ Custom rules |
| Rate Limiting | ❌ Basit | ✅ | ✅ |
| Analytics | Basic | Enhanced | Full |
| Page Rules | 3 | 20 | 50 |

**Öneri:** İlk aşamada **Free plan** yeterli. Mobile API olduğu için web attack yüzeyi küçük. WAF kuralları gerekince Pro'a geç.

**Cloudflare Kuralları (Free plan ile):**

| # | Kural | Tür |
|---|-------|------|
| 1 | `api.debate.app/*` → SSL Full Strict | SSL |
| 2 | `/api/v1/auth/*` → Rate limit (IP bazlı, 20/dk) | Cloudflare Rate Limiting |
| 3 | Swagger UI (`/swagger-ui/*`) → IP whitelist veya Country rule | Access Rule |
| 4 | Actuator (`/actuator/*`) → Block (Coolify internal'dan eriş) | Firewall Rule |
| 5 | `grafana.debate.app` → IP whitelist veya Cloudflare Access | Access Rule |

### 5.4 Farklı DNS'lerde Farklı Koruma Seviyeleri

**Soru:** Cloudflare 2 farklı DNS üzerinde farklı seviyede koruma sağlayabilir mi?

**Cevap:** EVET. Cloudflare'da koruma **domain bazlı değil, subdomain (DNS record) bazlı** yapılandırılır.

| Subdomain | Koruma Seviyesi | Nasıl |
|-----------|----------------|-------|
| `api.debate.app` | **Strict** — SSL Full Strict, WAF rules, rate limit, bot fight mode | DNS record → Proxied (orange cloud), SSL Full Strict, Custom Rules |
| `app.debate.app` | **Standard** — SSL Full Strict, cache rules, basic protection | DNS record → Proxied (orange cloud), Page Rules (cache) |
| `grafana.debate.app` | **High** — Cloudflare Access (SSO/Email whitelist), IP whitelist | DNS record → Proxied, Cloudflare Zero Trust → Access Policy |
| `files.debate.app` | **Minimal** — Sadece DNS routing, Cloudflare cache yok | DNS record → Proxied veya DNS-only (grey cloud) |

**Cloudflare'da koruma aktive etme adımları:**

1. **SSL/TLS:** Dashboard → SSL/TLS → Edge Certificates → Mode: Full (Strict)
2. **WAF (Pro plan):** Security → WAF → Custom Rules → Create rule
3. **Rate Limiting:** Security → WAF → Rate Limiting → Create rule
4. **Bot Protection:** Security → Bots → Bot Fight Mode → Enable
5. **Cloudflare Access (Zero Trust):** Zero Trust → Access → Applications → Create → Protect `grafana.debate.app`
6. **Page Rules:** Rules → Page Rules → Create (cache bypass, etc.)

### 5.5 Cache Stratejisi

**API Response'ları Cache'lenmemeli:**

| Endpoint | Cloudflare Cache | Neden |
|----------|-----------------|-------|
| `/api/v1/auth/*` | ❌ Bypass | Authentication stateful |
| `/api/v1/user/*` | ❌ Bypass | User data dinamik |
| `/api/v1/debates/*` | ❌ Bypass | Real-time data, WebSocket ile sync |
| `/api/v1/files/*` | ❌ Bypass | Presigned URL'ler TTL-based |
| `/api/v1/presence/*` | ❌ Bypass | Real-time presence |
| `/ws/*` | ❌ Bypass | WebSocket upgrade |

**Cloudflare Page Rule:**
```
api.debate.app/*
  Cache Level: Bypass
  Disable Performance
```

---

## Faz 6: Kafka & Debezium Production Config (Öncelik: ORTA)

### 6.1 Kafka Prod Issues

| # | Sorun | Mevcut | Yapılması Gereken |
|---|-------|--------|-------------------|
| 1 | Auto create topics | `"true"` | `"false"` — TopicConfig Java class'ları zaten topic'leri oluşturuyor |
| 2 | Replication factor | `1` (single broker) | Single broker → 1 kalabilir |
| 3 | Log retention | Default | `KAFKA_LOG_RETENTION_HOURS: 168` |
| 4 | Zookeeper-based | Zookeeper | KRaft migration düşünülebilir ama tek broker için acele değil |
| 5 | Debezium credentials | Hardcoded `admin/1234` | Dedicated `debezium` user + env substitution |
| 6 | file-service DLT topic | Tanımlı değil | `file.events.DLT` topic ekle |

### 6.2 Debezium Connector Hardening

**Çözüm:** Connector registration'ı runtime'da yap. `deploy-connectors.sh`'te env substitution kullan:

```bash
#!/bin/bash
export DEBEZIUM_DB_USER=${DEBEZIUM_DB_USER:-debezium}
export DEBEZIUM_DB_PASSWORD=${DEBEZIUM_DB_PASSWORD:-changeme}

envsubst < debezium/register-debate-outbox-connector.json | curl -X POST ...
```

---

## Faz 7: Swagger & API Documentation (Öncelik: ORTA)

### 7.1 Mevcut Durum

**Gateway aggregation mevcut:**
- `configs/api-gateway.yml`: Swagger UI aggregation (user, debate, file)
- Her serviste `springdoc-openapi` dependency mevcut

**Eksikler:**

| # | Sorun |
|---|-------|
| 1 | Swagger auth (Bearer token) yok |
| 2 | Prod'da Swagger kapatma mekanizması yok |
| 3 | Swagger public erişime açık |

### 7.2 Swagger Auth

**Her servisin BeanConfig'ine OpenAPI SecurityScheme ekle:**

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

Bu, Swagger UI'da "Authorize" butonunu aktive eder → token girilince tüm request'lere `Authorization: Bearer <token>` eklenir.

### 7.3 Prod Swagger Kontrolü

**Config-server'da profile-based toggle:**

```yaml
springdoc:
  api-docs:
    enabled: ${SWAGGER_ENABLED:false}
  swagger-ui:
    enabled: ${SWAGGER_ENABLED:false}
```

**Coolify env:** `SWAGGER_ENABLED=true` ile dev'de aç, prod'da kapat.

**Alternatif (daha güvenli):** Cloudflare Access ile `api.debate.app/swagger-ui*` path'ini koru.

### 7.4 API Versioning

**Mevcut:** Tüm endpoint'ler `/api/v1/` prefix'i ile. Bu implicit versioning.

**Öneri:** Mevcut yapıyı koru. Mobile app V1'e kilitli. Breaking change gerektiğinde `/api/v2/` ekle. URL prefix en pratik.

---

## Faz 8: Prod Profile & Config (Öncelik: KRİTİK)

### 8.1 Mevcut Durum

**Hiçbir servisde `application-prod.yml` yok.** Tüm config'ler development varsayılanları ile:
- `logging.level: DEBUG` (user-service, debate-service)
- `mail.host: mail-dev` (prod'da olmayacak)
- `eureka.server.enable-self-preservation: false` (prod'da `true` olmalı)
- MongoDB auth yok
- Redis auth yok

### 8.2 Yapılması Gerekenler

**Config-server'a prod profiller ekle:**

| Dosya | Değişiklik |
|-------|-----------|
| `configs/application-prod.yml` (yeni) | Shared prod overrides |
| `configs/user-service-prod.yml` (yeni) | User service prod overrides |
| `configs/debate-service-prod.yml` (yeni) | Debate service prod overrides |
| `configs/file-service-prod.yml` (yeni) | File service prod overrides |
| `configs/api-gateway-prod.yml` (yeni) | Gateway prod overrides |
| `configs/eureka-server-prod.yml` (yeni) | Eureka prod overrides |

**`configs/application-prod.yml` (shared prod overrides):**

```yaml
spring:
  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP_SERVERS:kafka:9092}
  data:
    mongodb:
      uri: ${MONGO_URI:mongodb://mongodb:27017/debate_db}
    redis:
      host: redis
      password: ${REDIS_PASSWORD:}
logging:
  level:
    com.founder: INFO
```

**`configs/user-service-prod.yml`:**

```yaml
spring:
  mail:
    host: ${MAIL_HOST}
    port: ${MAIL_PORT:587}
    username: ${MAIL_USERNAME}
    password: ${MAIL_PASSWORD}
    properties:
      mail.smtp.auth: true
      mail.smtp.starttls.enable: true
```

**`configs/eureka-server-prod.yml`:**

```yaml
eureka:
  server:
    enable-self-preservation: true
    eviction-interval-timer-in-ms: 60000
```

**`configs/api-gateway-prod.yml`:**

```yaml
springdoc:
  api-docs:
    enabled: ${SWAGGER_ENABLED:false}
  swagger-ui:
    enabled: ${SWAGGER_ENABLED:false}

cors:
  allowed-origins: ${CORS_ALLOWED_ORIGINS:https://debate.app,https://app.debate.app}
```

**Coolify'da Spring Profile aktive etme:**
```yaml
environment:
  SPRING_PROFILES_ACTIVE: prod
```

---

## Faz 9: Email Service Production (Öncelik: ORTA)

### 9.1 Mevcut Durum

- `maildev/maildev` container — sadece development
- user-service `spring.mail.host: mail-dev`, `port: 1025`

### 9.2 Prod Email Seçenekleri

| Seçenek | Fiyat | Kurulum | Güvenilirlik |
|---------|-------|---------|-------------|
| **Resend** | 100/gün ücretsiz, sonra $0.10/1000 | API key, SMTP | ✅ Modern, developer-friendly |
| Amazon SES | $0.10/1000 | AWS hesabı, domain verify | ✅ En ucuz ölçeklendirme |
| Mailgun | 1000/ay ücretsiz | API key, DNS records | ✅ Güvenilir |
| SendGrid | 100/gün ücretsiz | API key | ✅ Büyük ecosistem |

**Öneri:** **Resend** — Modern API, ücretsiz tier yeterli başlangıç için, SMTP uyumlu (Spring `JavaMailSender` ile çalışır).

**Kurulum:**
1. Resend hesabı aç → API key al
2. DNS record'ları ekle (SPF, DKIM, DMARC)
3. `MAIL_HOST=smtp.resend.com`, `MAIL_PORT=465`, `MAIL_USERNAME=resend`, `MAIL_PASSWORD=<api-key>`
4. Config-server'da `user-service-prod.yml`'e mail config ekle

---

## Faz 10: Livekit Planning (Öncelik: DÜŞÜK — Gelecek)

### 10.1 Ne Zaman Ayrı VPS

Livekit gerçek zamanlı video/audio SFU. CPU ve network I/O yoğun.

**Ölçütler:**
- Eşzamanlı 10'dan fazla video katılımcı → Ayrı VPS gerek
- Mevcut VPS Livekit + mikroservisler + observability → yetersiz
- Livekit minimum öneri: 4 vCPU, 8GB RAM, yüksek network bandwidth

### 10.2 Plan

| Aşama | Altyapı | Timing |
|-------|---------|--------|
| MVP (0-100 user) | Ayrı bir VPS (4 vCPU/8GB) veya managed Livekit Cloud | Livekit fazına girince |
| Growth (100-1000 user) | Livekit Cloud veya multi-region VPS | User base büyüyünce |
| Scale (1000+) | Kubernetes + Livekit cluster | Uzun vadeli |

### 10.3 Network Latency

- Livekit SFU user'a en yakın region'da olmalı
- Türkiye kullanıcıları → Frankfurt veya İstanbul region
- Cloudflare network'ü Livekit signaling için proxy olabilir
- TURN/STUN: Livekit built-in TURN server içerir — ayrı kurulum gerekmez

### 10.4 Coolify vs Bare-Metal vs Managed

| Yaklaşım | Artı | Eksi |
|----------|------|------|
| Ayrı VPS + Coolify | Kolay yönetim, aynı workflow | Kaynak paylaşımı |
| Ayrı VPS + Docker Compose (manuel) | Daha fazla kontrol | Yönetim overhead |
| **Managed Livekit Cloud** | Sıfır ops, scale, global edge | Ücretli, vendor lock-in |

**Öneri:** Livekit Cloud ile başla. MVP'de server management'a gerek yok.

---

## Faz 11: Maliyet Planı

### 11.1 Sabit Maliyetler (Aylık)

| Kale | Seçenek | Fiyat | Not |
|-------|---------|-------|-----|
| **Domain** | Namecheap/Cloudflare Registrar | ~$10-15/yıl | |
| **VPS (Ana)** | Hetzner ARM64 8GB | ~€7-15/ay | CAX21 (4 vCPU/8GB) |
| **Cloudflare** | Free plan | $0/ay | Başlangıç için yeterli |
| **Cloudflare R2** | 10GB ücretsiz | ~$0.015/GB/ay sonrası | Dosya storage |
| **R2 Operations** | Class A/B | Tahmini ~$1-5/ay | Presigned URL operations |
| **Email (Resend)** | 100/gün ücretsiz | $0/ay başlangıç | Sonra $0.10/1000 email |
| **Livekit (gelecek)** | Livekit Cloud Free veya ayrı VPS | $0 veya ~€7-15/ay | MVP sonrası |

### 11.2 Toplam Tahmini (Aylık)

| Senaryo | Maliyet |
|---------|---------|
| **MVP (ilk 6 ay)** | Domain ($1) + VPS ($10) + R2 ($1) = **~$12/ay** |
| **Growth (6-12 ay)** | + Cloudflare Pro ($20) = **~$32/ay** |
| **Livekit (12+ ay)** | + Ayrı VPS ($15) veya Livekit Cloud ($50+) = **~$50-80/ay** |

### 11.3 VPS Sizing Hesaplaması

| Bileşen | RAM (Limit) |
|---------|-------------|
| PostgreSQL x3 | 1.5 GB |
| MongoDB | 512 MB |
| Redis | 256 MB |
| Kafka + Zookeeper | 1024 MB |
| Kafka Connect | 512 MB |
| Config Server | 256 MB |
| Eureka Server | 256 MB |
| API Gateway | 384 MB |
| User Service | 384 MB |
| Debate Service | 512 MB |
| File Service | 256 MB |
| Prometheus | 256 MB |
| Grafana | 256 MB |
| Loki | 256 MB |
| Promtail | 128 MB |
| Tempo | 256 MB |
| **Toplam Limit** | **~6.5 GB** |
| OS + Coolify + Buffer | ~1.5 GB |
| **Toplam Gerekli** | **~8 GB** |

**8 GB VPS yeterli ama sıkı. 16 GB rahat.**

---

## Faz Uygulama Sırası ve Paralellik

```
Faz 1: Security Hardening (1-3 gün)
    ├── 1.1 Secrets rotation + DB user separation
    ├── 1.2 CORS cleanup
    └── 1.3 DB user creation
         ↓
Faz 2: Docker & Networking (1-2 gün)
    ├── 2.1 docker-compose.prod.yml oluştur
    ├── 2.2 Resource limits
    ├── 2.3 Health checks
    └── 2.4 ARM image verification
         ↓
Faz 8: Prod Profile & Config (1-2 gün) ← Faz 1-2 sonrası
    ├── 8.2 Prod config dosyaları
    └── Environment variable standardizasyonu
         ↓
    ┌────────────────┬────────────────┐
    ↓                ↓                ↓
Faz 5: Domain     Faz 4: R2       Faz 6: Kafka
(1 gün)           (0.5 gün)        (1 gün)
    ↓                ↓                ↓
    └────────────────┬────────────────┘
                     ↓
              Faz 9: Email (0.5 gün)
                     ↓
              Faz 3: Observability (3-5 gün)
                     ↓
              Faz 7: Swagger (0.5 gün)
                     ↓
              Faz 10: Livekit (gelecek)
```

**Paralel yapılabilecek işler:**

| İş | Paralel Yapılabilir mi | Not |
|----|----------------------|-----|
| Faz 1 + Faz 2 | ✅ Evet | Bağımsız alanlar |
| Faz 5 + Faz 4 + Faz 6 | ✅ Evet | Domain + R2 + Kafka bağımsız |
| Faz 3 + Faz 7 | ✅ Evet | Observability + Swagger bağımsız |
| Faz 8 → Faz 5 | ❌ Sıralı | Prod config domain bilgisine ihtiyaç duyabilir |

---

## Faz Giriş/Çıkış Kriterleri

### Faz 1 — Security Hardening

| Kriter | Detay |
|--------|-------|
| **Giriş** | Mevcut kod tabanı, `.env` dosyası mevcut |
| **Çıkış** | Tüm secret'lar güçlü değerlerle yeniden üretilmiş, DB user'ları ayrılmış, CORS cleanup yapılmış, Debezium credential'ları env'den geliyor |

### Faz 2 — Docker & Networking

| Kriter | Detay |
|--------|-------|
| **Giriş** | Faz 1 tamamlanmış |
| **Çıkış** | `docker-compose.prod.yml` mevcut, sadece api-gateway port expose, resource limits tanımlı, health checks tamamlanmış, ARM uyumsuz imagelar replace edilmiş |

### Faz 8 — Prod Profile

| Kriter | Detay |
|--------|-------|
| **Giriş** | Faz 1 + Faz 2 tamamlanmış |
| **Çıkış** | Her servis için `*-prod.yml` mevcut, logging INFO seviyesinde, mail prod SMTP'ye bağlı, Eureka self-preservation açık, Swagger kapatılabilir |

### Faz 5 — Domain & Cloudflare

| Kriter | Detay |
|--------|-------|
| **Giriş** | Faz 2 tamamlanmış |
| **Çıkış** | `api.debate.app` Cloudflare üzerinden api-gateway'e routing yapıyor, SSL Full Strict aktif, Cloudflare rules tanımlı |

### Faz 3 — Observability

| Kriter | Detay |
|--------|-------|
| **Giriş** | Faz 2 tamamlanmış (resource limits belli) |
| **Çıkış** | Prometheus tüm servislerden metric scrape ediyor, Grafana dashboard'ları mevcut, Loki log topluyor, alerting aktif |

---

## Deploy Öncesi Checklist

### Kritik (Deploy engel)

- [ ] Tüm secret'lar yeniden üretilmiş (`openssl rand -base64 64`)
- [ ] PostgreSQL dedicated user'lar oluşturulmuş
- [ ] MongoDB authentication aktive edilmiş
- [ ] Redis password koruması eklenmiş
- [ ] CORS wildcard → config-driven origins
- [ ] `docker-compose.prod.yml` oluşturulmuş
- [ ] Sadece api-gateway port expose
- [ ] Resource limits tanımlı
- [ ] Health checks tamamlanmış
- [ ] Prod profile config dosyaları mevcut
- [ ] Debezium connector credential'ları env'den geliyor

### Yüksek (Deploy sonrası ilk hafta)

- [ ] Domain + Cloudflare DNS aktif
- [ ] SSL Full Strict
- [ ] R2 bucket + env variables
- [ ] Kafka `auto.create.topics.enable=false`
- [ ] file-service DLT topic
- [ ] Email service (Resend) aktif
- [ ] Swagger prod'da kapatılmış veya erişim kısıtlı

### Orta (İlk ay)

- [ ] Prometheus + Grafana kurulu
- [ ] JVM, DB, Redis, Kafka metrikleri toplanıyor
- [ ] Loki log aggregation aktif
- [ ] Alerting (Telegram/Discord) aktif
- [ ] Grafana dashboard'ları oluşturulmuş

### Düşük (Gelecek)

- [ ] Distributed tracing (Tempo)
- [ ] Livekit planlama
- [ ] KRaft migration
- [ ] Multi-broker Kafka

---

> **Toplam tahmini çaba:** 2-3 hafta (tek geliştirici, part-time)
> **Kritik fazlar (Faz 1-2-8):** 3-5 gün
> **Production-ready olma:** Faz 1-2-8-5-4 tamamlandığında deploy yapılabilir
> **Full observability:** Faz 3 ek 3-5 gün
