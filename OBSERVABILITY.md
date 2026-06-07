# Observability & Data Flow Guide

## Stack

```
Container Logları → Promtail → Loki → Grafana (Logs)
App Metrikleri   → Prometheus → Grafana (Metrics)
Request Trace    → Spring Boot → Tempo → Grafana (Traces) ⚠️ SB 4.0.5 bug — sonra
```

| Araç | Görevi | Erişim |
|------|--------|--------|
| **Promtail** | Docker log'larını toplar | Otomatik |
| **Loki** | Log'ları depolar, sorgulanır | Grafana → Explore → Loki |
| **Prometheus** | Metrikleri depolar | Grafana → Explore → Prometheus |
| **Grafana** | Hepsi tek panelde | `https://grafana.contraz.app` (admin/admin) |

---

## Grafana Sorguları

### Loki (Log)

| Amaç | Sorgu |
|------|-------|
| api-gateway tüm loglar | `{service="api-gateway"}` |
| debate-service hataları | `{service="debate-service"} \|= "ERROR"` |
| user-service logları | `{service="user-service"}` |
| Spesifik endpoint | `{service="api-gateway"} \|= "/auth/login"` |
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
| Kafka consumer lag | `kafka_consumer_fetch_manager_records_lag` |

### Dashboard Import

Grafana → Dashboards → Import:
- **4701** → JVM Micrometer (tüm servislerin JVM durumu)
- **19004** → Spring Boot 3 (HTTP + JVM + DB metrikleri)

---

## Data Flow Canlı İzleme

### SSH Tunnel (IntelliJ rahatlığı, port açmadan)

```bash
ssh -L 5432:user-pg:5432 \
    -L 5433:debate-pg:5432 \
    -L 6379:app-redis:6379 \
    -L 27017:mongodb:27017 \
    root@sunucu-ip -N
```

IntelliJ → Database → `localhost:port` bağlan. Kapatmak için `Ctrl+C`.

### PostgreSQL

```bash
# user-service DB
docker exec user-pg psql -U admin -d user_db -c "\dt"
docker exec user-pg psql -U admin -d user_db -c "SELECT id, email, username, created_at FROM users"

# debate-service DB
docker exec debate-pg psql -U admin -d debate_db -c "SELECT id, title, status, creator_id FROM debates"
docker exec debate-pg psql -U admin -d debate_db -c "SELECT * FROM debate_participants WHERE debate_id = 1"
docker exec debate-pg psql -U admin -d debate_db -c "SELECT * FROM votes WHERE debate_id = 1"
docker exec debate-pg psql -U admin -d debate_db -c "SELECT * FROM outbox_events ORDER BY created_at DESC LIMIT 10"
```

### MongoDB

```bash
docker exec mongodb mongosh -u admin -p secret --authenticationDatabase admin \
  --eval "db.getSiblingDB('debate_db').debate_sessions.find().limit(3)"

docker exec mongodb mongosh -u admin -p secret --authenticationDatabase admin \
  --eval "db.getSiblingDB('debate_db').debate_arguments.find({}, {argument:1, user:1}).limit(5)"
```

### Redis

```bash
# Tüm key'ler
docker exec app-redis redis-cli -a "$REDIS_PASSWORD" --no-auth-warning KEYS '*'

# Canlı debate
docker exec app-redis redis-cli -a "$REDIS_PASSWORD" --no-auth-warning HGETALL "debate:live:1"

# Katılımcılar
docker exec app-redis redis-cli -a "$REDIS_PASSWORD" --no-auth-warning ZRANGE "debate:participants:1" 0 -1

# Oy sayıları
docker exec app-redis redis-cli -a "$REDIS_PASSWORD" --no-auth-warning HGETALL "debate:votes:1"

# Canlı komut izleme
docker exec app-redis redis-cli -a "$REDIS_PASSWORD" --no-auth-warning MONITOR
```

### Kafka

```bash
# Topic listesi
docker exec kafka kafka-topics --bootstrap-server localhost:9092 --list

# debate.events canlı izle
docker exec kafka kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic debate.events --from-beginning

# user.events canlı izle
docker exec kafka kafka-console-consumer --bootstrap-server localhost:9092 \
  --topic user.events --from-beginning

# Consumer group durumu
docker exec kafka kafka-consumer-groups --bootstrap-server localhost:9092 \
  --describe --group debate-service-group
```

---

## Hata Ayıklama Akışı

```
1. Prometheus → 5xx artışı gör
2. Grafana → Explore → Loki → {service="api-gateway"} |= "ERROR"
3. Hata mesajını oku
4. Redis/Kafka/DB bağlantılarını kontrol et
5. Düzelt, redeploy et
```

---

## Tracing (Tempo) — ⚠️ Beklemede

Spring Boot 4.0.5'te `ObservationRegistry` auto-config bug'ı nedeniyle traceId'ler boş.
Next patch release bekleniyor. Jar'lar mevcut, bean oluşmuyor. Fix gelince:

```
Client → api-gateway (JWT) → user-service (DB) → Kafka (event) → debate-service (MongoDB + Redis)
  └── traceId: 6602f5b... ── her adımda aynı ──┘
```

---

## Prod Checklist

| # | Konu | Durum |
|---|------|-------|
| 1 | Grafana Alert (5xx > threshold) | ❌ Eklenecek |
| 2 | Dashboard import (4701, 19004) | ❌ 5 dk |
| 3 | Loki retention (disk dolmasın) | ❌ `retention_period: 168h` ekle |
| 4 | Prometheus retention | ❌ `--storage.tsdb.retention.time=15d` |
| 5 | Tracing (Tempo) | ❌ SB 4.0.x patch bekle |
| 6 | SSH tunnel ile DB erişimi | ✅ |
| 7 | Rate limit monitoring | ✅ Prometheus 429 sayar |
