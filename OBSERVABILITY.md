# Observability & Data Flow Guide

## Stack

```
Container Logları → Promtail → Loki → Grafana (Logs)
App Metrikleri   → Prometheus → Grafana (Metrics)
Request Trace    → Spring Boot → Tempo → Grafana (Traces) ⚠️ SB 4.0.5 bug — beklemede
```

| Araç | Görevi | Erişim |
|------|--------|--------|
| **Promtail** | Docker log'larını toplar | Otomatik |
| **Loki** | Log'ları depolar, sorgulanır | Grafana → Explore → Loki |
| **Prometheus** | Metrikleri depolar | Grafana → Explore → Prometheus |
| **Grafana** | Hepsi tek panelde | `https://grafana.contraz.app` (admin/admin) |
| **Tempo** | Request tracing (beklemede) | Grafana → Explore → Tempo |

---

## Dashboard Import

Grafana → Dashboards → Import:

| ID | İçerik | Data Source |
|----|--------|-------------|
| `4701` | JVM Micrometer — heap, GC, threads | Prometheus |
| `19004` | Spring Boot 3 — HTTP rate, error, latency | Prometheus |
| `11378` | Sistem — CPU, RAM, disk, network | Prometheus |

Redis ve Kafka dashboard'ları için Explore üzerinden manuel sorgu yeterli (bkz. aşağı).

---

## Grafana Sorguları

### Loki (Log)

| Amaç | Sorgu |
|------|-------|
| api-gateway tüm loglar | `{service="api-gateway"}` |
| debate-service hataları | `{service="debate-service"} |= "ERROR"` |
| user-service logları | `{service="user-service"}` |
| file-service logları | `{service="file-service"}` |
| Spesifik endpoint | `{service="api-gateway"} |= "/auth/login"` |
| Son 15dk loglar | Üstten zaman aralığını `Last 15 minutes` seç |

### Prometheus (Metrik)

| Amaç | Sorgu |
|------|-------|
| Request rate | `rate(http_server_requests_seconds_count[5m])` |
| Error rate (4xx/5xx) | `rate(http_server_requests_seconds_count{status=~"4..|5.."}[5m])` |
| 95th percentile latency | `histogram_quantile(0.95, rate(http_server_requests_seconds_bucket[5m]))` |
| Heap kullanımı | `jvm_memory_used_bytes{area="heap"} / jvm_memory_max_bytes{area="heap"}` |
| GC sıklığı | `rate(jvm_gc_pause_seconds_count[5m])` |
| Aktif thread | `jvm_threads_live_threads` |
| Redis komut gecikmesi | `rate(lettuce_command_completed_seconds_sum[5m])` |
| Kafka tüketilen mesaj | `kafka_consumer_fetch_manager_records_consumed_total` |
| Kafka consumer lag (en kritik) | `kafka_consumer_fetch_manager_records_lag` |
| HikariCP aktif bağlantı | `hikaricp_connections_active` |
| HikariCP bekleyen bağlantı | `hikaricp_connections_pending` |

---

## Metrik Yorumlama Rehberi

### JVM Heap

| Metrik | Normal | Alarm (incele) | Kritik (müdahale et) |
|--------|--------|-----------------|---------------------|
| Heap Used/Max | %10-60 | > %80 | > %90 → leak veya yetersiz Xmx |
| GC Pause (p99) | < 50ms | > 200ms | > 1s → GC tuning |
| Thread Count | 20-80 | Sabit artıyorsa | Sürekli yeni thread → leak |

WebFlux (api-gateway) non-blocking olduğu için heap kullanımı düşüktür.
Asıl dikkat: **direct memory** — `jvm_buffer_total_capacity_bytes{id="direct"}`

### HikariCP (debate-service, user-service, file-service)

| Metrik | Normal | Alarm |
|--------|--------|-------|
| Active Connections | 0-10 idle, 5-15 yük altında | max'a yaklaşıyorsa pool yetmiyor |
| Pending Connections | 0 | > 0 → tüm connection'lar meşgul |
| Connection Timeout | 0 | > 0 → bağlantı alınamamış |

### Redis

| Metrik | Normal | Alarm |
|--------|--------|-------|
| Command Latency | < 1ms | > 10ms → Redis yük altında |
| Connection Count | 4-8 | Sabit kalmalı, leak yapmamalı |

### Kafka

| Metrik | Normal | Alarm |
|--------|--------|-------|
| Consumer Lag | 0-10 | > 1000 → consumer yetişemiyor |
| Records Consumed Rate | İstekle orantılı | 0 → consumer durmuş |

---

## Data Flow Canlı İzleme

### SSH Tunnel (IntelliJ rahatlığı, port açmadan)

Sunucuda container IP'lerini al:
```bash
docker inspect --format '{{.Name}} {{range .NetworkSettings.Networks}}{{.IPAddress}} {{end}}' \
  $(docker ps --filter "name=postgres-user" -q) \
  $(docker ps --filter "name=postgres-debate" -q) \
  $(docker ps --filter "name=postgres-file" -q) \
  $(docker ps --filter "name=mongodb" -q) \
  $(docker ps --filter "name=app-redis" -q)
```

Çıkan `10.0.5.x` IP'leri ile lokal terminalde tunnel kur:
```bash
ssh contraz \
    -L 5432:<user-pg-ip>:5432 \
    -L 5433:<debate-pg-ip>:5432 \
    -L 5434:<file-pg-ip>:5432 \
    -L 6379:<app-redis-ip>:6379 \
    -L 27017:<mongodb-ip>:27017 \
    -N
```

IntelliJ → Database → `localhost:port` bağlan. Kapatmak için `Ctrl+C`.

| Data Source | Host | Port | User | Password | DB |
|-------------|------|------|------|----------|-----|
| PostgreSQL | `localhost` | `5432` | `admin` | `1234` | `user_db` |
| PostgreSQL | `localhost` | `5433` | `admin` | `1234` | `debate_db` |
| PostgreSQL | `localhost` | `5434` | `admin` | `1234` | `file_db` |
| MongoDB | `localhost` | `27017` | `admin` | `secret` | `debate_db` |
| Redis | `localhost` | `6379` | — | `.env`'deki REDIS_PASSWORD | `0` |

### PostgreSQL (sunucuda direkt CLI)

```bash
docker exec $(docker ps --filter "name=postgres-user" -q) psql -U admin -d user_db -c "SELECT id, email, username FROM users"
docker exec $(docker ps --filter "name=postgres-debate" -q) psql -U admin -d debate_db -c "SELECT id, title, status FROM debates"
docker exec $(docker ps --filter "name=postgres-debate" -q) psql -U admin -d debate_db -c "SELECT * FROM outbox_events ORDER BY created_at DESC LIMIT 10"
```

### MongoDB (sunucuda direkt CLI)

```bash
docker exec $(docker ps --filter "name=mongodb" -q) mongosh -u admin -p secret --authenticationDatabase admin \
  --eval "db.getSiblingDB('debate_db').debate_sessions.find().limit(3)"
```

### Redis (sunucuda direkt CLI)

```bash
# Canlı komut izleme
docker exec $(docker ps --filter "name=app-redis" -q) redis-cli -a "$REDIS_PASSWORD" --no-auth-warning MONITOR

# Canlı debate
docker exec $(docker ps --filter "name=app-redis" -q) redis-cli -a "$REDIS_PASSWORD" --no-auth-warning HGETALL "debate:live:1"
```

### Kafka (sunucuda direkt CLI)

```bash
# Topic listesi
docker exec $(docker ps --filter "name=kafka" -q) kafka-topics --bootstrap-server localhost:9092 --list

# debate.events canlı izle
docker exec $(docker ps --filter "name=kafka" -q) kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic debate.events

# Consumer group durumu (lag kontrolü)
docker exec $(docker ps --filter "name=kafka" -q) kafka-consumer-groups --bootstrap-server localhost:9092 \
  --describe --group debate-service-group
```

### Kafka UI (görsel, isteğe bağlı)

```bash
docker compose -f docker-compose.yaml -f docker-compose.dev.yaml up -d kafka-ui
# Sonra container IP'sini alıp SSH tunnel'a ekle: -L 8084:<ip>:8080
# Tarayıcıda http://localhost:8084
```

---

## Hata Ayıklama Akışı

```
1. Grafana → 19004 dashboard → 5xx spike var mı?
2. Grafana → Explore → Loki → {service="servis"} |= "ERROR"
3. Hata mesajını oku
4. Redis/Kafka/DB bağlantılarını kontrol et
5. Düzelt, redeploy et
```

---

## Günlük Kontrol Rutini (10sn)

1. Grafana → 19004 dashboard → HTTP error rate normal mi?
2. 4701 dashboard → heap %80 altında mı?
3. Prometheus → `kafka_consumer_fetch_manager_records_lag` sıfır mı?
4. Loki → `{service="api-gateway"} |= "ERROR"` yeni hata var mı?

---

## Tracing (Tempo) — ⚠️ Beklemede

Spring Boot 4.0.5'te `ObservationRegistry` auto-config bug'ı nedeniyle hiçbir serviste traceId üretilmiyor.
Jar'lar classpath'te mevcut, manuel bean denemesi de çalışmadı. Spring Boot 4.0.x patch release bekleniyor.

Fix gelince:
```
Client → api-gateway (JWT) → user-service (DB) → Kafka (event) → debate-service (MongoDB + Redis)
  └── traceId: 6602f5b... ── her adımda aynı ──┘
```

---

## Prod Checklist

| # | Konu | Durum |
|---|------|-------|
| 1 | Grafana Alert (5xx > threshold, high latency) | ❌ Eklenecek |
| 2 | Dashboard import (4701, 19004, 11378) | ✅ |
| 3 | Loki retention (disk dolmasın) | ❌ `limits_config.retention_period: 168h` |
| 4 | Prometheus retention | ❌ `--storage.tsdb.retention.time=15d` |
| 5 | Tracing (Tempo) | ❌ SB 4.0.x patch bekle |
| 6 | SSH tunnel ile DB erişimi | ✅ |
| 7 | Rate limit monitoring | ✅ Prometheus 429 sayar |
| 8 | Promtail healthcheck | ✅ |
