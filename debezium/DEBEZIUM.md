# DEBEZIUM.md — CDC (Change Data Capture) Outbox Pattern

> Debezium 2.7 + PostgreSQL logical replication + Kafka Connect
> **Durum:** Aktif geliştirme (feature/debezium-cdc)

---

## 1. Mimari

```
Service → OutboxHelper.saveOutbox() → @Transactional COMMIT
    → PostgreSQL WAL (logical replication)
    → Debezium Source Connector → EventRouter SMT
    → Kafka topic (aggregate type üzerinden route)
    → Topic-specific consumers
```

### Kaldırılan Bileşenler

| Bileşen | Durum |
|---------|-------|
| `OutboxProcessor` (@Scheduled 2s) | Silindi |
| `processed` / `processed_at` sütunları | Kaldırıldı |
| `findAllByProcessedFalse...` query | Kaldırıldı |

### Eklenen Bileşenler

| Bileşen | Açıklama |
|---------|----------|
| `payload_type` sütunu | EventRouter SMT'nin `__TypeId__` header'ını doldurması için |
| `OutboxCleanupScheduler` | @Scheduled saatlik — 1 saatten eski satırları siler |
| `kafka-connect` container | debezium/connect:2.7 |
| Connector JSON dosyaları | `debezium/` dizininde |

---

## 2. Outbox Tablosu

### debate-service (`debate_db.outbox_events`)

```sql
CREATE TABLE outbox_events (
    id            UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid   VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'debate',
    payload_type  VARCHAR(255) NOT NULL,
    payload       JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### user-service (`user_db.outbox_events`)

```sql
CREATE TABLE outbox_events (
    id            UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid   VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'user',
    payload_type  VARCHAR(255) NOT NULL,
    payload       JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### notification-service (`notification_db.outbox_events`)

```sql
CREATE TABLE outbox_events (
    id            UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid   VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL DEFAULT 'notification',
    payload_type  VARCHAR(255) NOT NULL,
    payload       JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

Notification delivery event'lerinde `aggregateid` recipient user ID olarak kullanılır. Aynı kullanıcının delivery event'leri bu sayede aynı Kafka partition'ında sıralanır.

### file-service (`file_db.outbox_events`)

```sql
CREATE TABLE outbox_events (
    id            UUID DEFAULT gen_random_uuid() PRIMARY KEY,
    aggregateid   VARCHAR(255) NOT NULL,
    aggregatetype VARCHAR(255) NOT NULL,
    payload_type  VARCHAR(255) NOT NULL,
    payload       JSONB NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

---

## 3. EventRouter SMT Transformasyonu

```
DB INSERT (outbox_events)           →  Kafka Message
─────────────────────────────────────────────────────────
id = "7c..."                        →  Header: __EventId__
aggregateid = 5                      →  Key: "5"
payload_type = "com...DebateCreatedEvent" →  Header: __TypeId__
payload = {"debateId":5,...}         →  Value: {"debateId":5,...}

aggregatetype = "debate"              → Topic: debate.events
```

EventRouter `aggregatetype` alanını route değeri olarak kullanır. `aggregateid` Kafka key olarak korunur; `payload_type` ve outbox UUID'si sırasıyla `__TypeId__` ve `__EventId__` header'larına taşınır. Consumer'lar `__TypeId__` header'ından deserialization yapar, notification consumer'ları idempotency için `__EventId__` header'ını kullanır.

---

## 4. Connector Konfigürasyonu

| Parametre | user-outbox | debate-outbox | file-outbox | notification-outbox |
|-----------|-------------|---------------|-------------|---------------------|
| `database.hostname` | postgres-user | postgres-debate | postgres-file | postgres-notification |
| `database.dbname` | user_db | debate_db | file_db | notification_db |
| `database.user` | debezium | debezium | debezium | debezium |
| `slot.name` | debezium_user | debezium_debate | debezium_file | debezium_notification |
| `publication.name` | dbz_user_outbox_pub | dbz_debate_outbox_pub | dbz_file_outbox_pub | dbz_notification_outbox_pub |
| `publication.autocreate.mode` | disabled | disabled | disabled | disabled |
| `route.by.field` | aggregatetype | aggregatetype | aggregatetype | aggregatetype |
| `route.topic.replacement` | `${routedByValue}.events` | `${routedByValue}.events` | `${routedByValue}.events` | `${routedByValue}.events` |
| `plugin.name` | pgoutput | pgoutput | pgoutput | pgoutput |
| `snapshot.mode` | never | never | never | never |

Aggregate type değerleri topic'e şu şekilde route edilir:

| Service | `aggregatetype` | Kafka topic |
|---------|-----------------|-------------|
| user-service | `user` | `user.events` |
| user-service | `social` | `social.events` |
| user-service | `club` | `club.events` |
| user-service | `moderation` | `moderation.events` |
| user-service | `moderation.debate` | `moderation.debate.events` |
| user-service | `moderation.file` | `moderation.file.events` |
| debate-service | `debate` | `debate.events` |
| debate-service | `moderation` | `moderation.events` |
| file-service | `profile-picture` | `profile-picture.events` |
| file-service | `club-banner` | `club-banner.events` |
| notification-service | `notification` | `notification.events` |

`docker-compose.yaml` içindeki inline connector konfigürasyonunda `${routedByValue}` ifadesi Compose interpolation'ını engellemek için `$${routedByValue}` olarak yazılır.

Notification connector'ı `postgres-notification/notification_db` veritabanındaki `outbox_events` tablosunu `dbz_notification_outbox_pub` publication'ı üzerinden okur, `aggregatetype=notification` kayıtlarını `notification.events` topic'ine yazar ve `aggregateid` değerini Kafka key olarak korur.

### Consumer group matrisi

| Consumer | Topic | Group ID |
|----------|-------|----------|
| debate user sync | `user.events` | `debate-user-sync` |
| debate social sync | `social.events` | `debate-social-sync` |
| debate club sync | `club.events` | `debate-club-sync` |
| debate Mongo sync | `debate.events` | `debate-mongo-sync` |
| debate cache sync | `debate.events` | `debate-cache-sync` |
| debate WebSocket sync | `debate.events` | `debate-websocket-sync` |
| debate LiveKit sync | `debate.events` | `debate-livekit-sync` |
| debate reaction sync | `debate.events` | `debate-reaction-sync` |
| file user sync | `user.events` | `file-user-sync` |
| file club sync | `club.events` | `file-club-sync` |
| user profile sync | `profile-picture.events` | `user-file-profile-sync` |
| user club sync | `club-banner.events` | `user-file-club-sync` |
| notification social sync | `social.events` | `notification-social-sync` |
| notification club sync | `club.events` | `notification-club-sync` |
| notification debate sync | `debate.events` | `notification-debate-sync` |
| notification WebSocket sync | `notification.events` | `notification-websocket-sync` |
| user moderation report sync | `moderation.events` | `user-moderation-sync` |
| debate moderation content sync | `moderation.debate.events` | `debate-moderation-content-sync` |
| file moderation content sync | `moderation.file.events` | `file-moderation-content-sync` |
| notification moderation sync | `moderation.events` | `notification-moderation-sync` |

---

## 5. Local Development

### Hızlı Başlangıç (tek komut)

```bash
# Build + Infrastructure + Services + Connector deploy
# NOT: dev.sh henüz oluşturulmadı. Bunun yerine:
#   docker compose up -d    (container'ları başlatır, connector'lar otomatik deploy edilir)
```

### Script Komutları

```bash
./scripts/dev.sh <command>

# Infrastructure
./scripts/dev.sh infra-up        # Docker bağımlılıklarını başlat + connector deploy
./scripts/dev.sh infra-down      # Docker'ı durdur
./scripts/dev.sh infra-status    # Container + connector durumu
./scripts/dev.sh infra-reset     # Volume'ları sil + sıfırdan başlat

# Services (local JVM)
./scripts/dev.sh build           # Tüm servisleri build et
./scripts/dev.sh services-up    # Servisleri dev profile ile başlat
./scripts/dev.sh services-down   # Servisleri durdur

# Full
./scripts/dev.sh up              # build + infra-up + services-up
./scripts/dev.sh down            # services-down + infra-down

# Debezium
./scripts/dev.sh test-debezium   # E2E CDC test
```

### Adım Adım Başlangıç

```bash
# 1. Infrastructure'ı ayağa kaldır
./scripts/dev.sh infra-up

# 2. Servisleri build et ve başlat
./scripts/dev.sh build
./scripts/dev.sh services-up

# 3. AKHQ → http://localhost:8084
```

### Port Haritası

| Servis | Port | URL |
|--------|------|-----|
| API Gateway | 8080 | http://localhost:8080 |
| User Service | 8081 | http://localhost:8081 |
| Debate Service | 8088 | http://localhost:8088 |
| Config Server | 8888 | http://localhost:8888 |
| Eureka | 8761 | http://localhost:8761 |
| Kafka Connect | 8083 | http://localhost:8083 |
| AKHQ | 8084 | http://localhost:8084 |
| MailDev | 1080 | http://localhost:1080 |
| PostgreSQL (user) | 5432 | localhost:5432/user_db |
| PostgreSQL (debate) | 5433 | localhost:5433/debate_db |
| MongoDB | 27017 | localhost:27017 |
| Redis | 6379 | localhost:6379 |
| Kafka | 29092 | localhost:29092 |

### Connector Yönetimi

```bash
# Connector sil (yeniden deploy için)
curl -X DELETE http://localhost:8083/connectors/user-outbox-connector
curl -X DELETE http://localhost:8083/connectors/debate-outbox-connector

# Connector pause/resume
curl -X PUT http://localhost:8083/connectors/user-outbox-connector/pause
curl -X PUT http://localhost:8083/connectors/user-outbox-connector/resume

# Task restart
curl -X POST http://localhost:8083/connectors/user-outbox-connector/tasks/0/restart
```

---

## 6. Production Gereksinimleri

### PostgreSQL

```ini
# postgresql.conf
wal_level = logical
max_wal_senders = 4
max_replication_slots = 4
wal_keep_size = 1GB
max_slot_wal_keep_size = 2GB
```

### Publication Oluşturma (Admin)

Publication'lar admin tarafından önceden oluşturulmalı ve Debezium'a devredilmelidir. Connector konfigürasyonunda `publication.autocreate.mode: disabled` olarak ayarlandığı için, Debezium publication'ı kendisi oluşturmaz — mevcut publication'ı kullanır.

```sql
-- user_db
CREATE PUBLICATION dbz_user_outbox_pub FOR TABLE outbox_events;

-- debate_db
CREATE PUBLICATION dbz_debate_outbox_pub FOR TABLE outbox_events;

-- file_db
CREATE PUBLICATION dbz_file_outbox_pub FOR TABLE outbox_events;

-- notification_db
CREATE PUBLICATION dbz_notification_outbox_pub FOR TABLE outbox_events;
```

### Debezium Replication User

Admin password yerine dedicated `debezium` kullanıcısı kullanılır. Bu kullanıcıya sadece gereken minimum yetkiler verilir.

```sql
-- Her veritabanında (user_db, debate_db, file_db, notification_db) çalıştır
CREATE ROLE debezium REPLICATION LOGIN PASSWORD 'secure_password';
GRANT CONNECT ON DATABASE <db_name> TO debezium;
GRANT USAGE ON SCHEMA public TO debezium;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO debezium;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO debezium;
```

> **Not:** Connector JSON dosyalarında `database.user` hardcoded olarak `debezium` ayarlanmıştır. Password ise `${DEBEZIUM_DB_PASSWORD}` environment variable ile Kafka Connect container'ına iletilir.

### Kafka Connect

```yaml
# docker-compose (prod)
kafka-connect:
  image: debezium/connect:2.7
  environment:
    BOOTSTRAP_SERVERS: kafka:9092
    CONFIG_STORAGE_REPLICATION_FACTOR: 3
    OFFSET_STORAGE_REPLICATION_FACTOR: 3
    STATUS_STORAGE_REPLICATION_FACTOR: 3
    KAFKA_HEAP_OPTS: "-Xms2G -Xmx2G"
```

### Kafka

```ini
# Broker config
auto.create.topics.enable=false
offsets.topic.replication.factor=3
```

Connector internal topic'ler (`connect_configs`, `connect_offsets`, `connect_statuses`) prod'da replication factor=3 olmalı.

### Connector Config (prod override)

```json
{
  "database.user": "debezium",
  "database.password": "${DEBEZIUM_DB_PASSWORD}",
  "publication.autocreate.mode": "disabled",
  "snapshot.mode": "schema_only",
  "tasks.max": "1"
}
```

---

## 7. Monitoring Roadmap

### Mevcut (Local)

| Araç | Kapsam |
|------|--------|
| AKHQ (localhost:8084) | Topic browse, consumer lag, connector status |
| Connect REST API (localhost:8083) | Connector CRUD, status, config |

### Planlanan (Production)

| Araç | Kapsam | Durum |
|------|--------|-------|
| Prometheus + JMX Exporter | Connect metrics, Debezium lag, throughput | Planlandı |
| Grafana Dashboard | Historical metrics, trend | Planlandı |
| Alertmanager | Connector failure, lag threshold, task crash | Planlandı |

### JMX Metric'ler

| Metric | Açıklama |
|--------|----------|
| `connect-worker-metrics:connector-count` | Aktif connector sayısı |
| `connect-worker-metrics:connector-startup-failure-total` | Başarısız başlatma |
| `source-task-metrics:source-record-poll-total` | Okunan kayıt sayısı |
| `source-task-metrics:source-record-output-total` | Kafka'ya yazılan kayıt |
| `debezium-postgres-source:*` | WAL position, snapshot progress |

---

## 8. Sorun Giderme

| Sorun | Neden | Çözüm |
|-------|-------|-------|
| Connector FAILED | PG bağlantı hatası | PG healthcheck + connector restart |
| WAL birikimi | Debezium yavaş okuyor | `wal_keep_size` artır, connector task sayısını kontrol et |
| Replication slot inactive | Connect container down | Slot otomatik resume, connector restart |
| Event gelmiyor | `snapshot.mode=never` + ilk deploy | Connector delete + recreate (slot sıfırlanır) |
| `__TypeId__` veya `__EventId__` header eksik | `payload_type` veya `id` alanı boş | OutboxHelper ve connector additional placement ayarını kontrol et |
| Duplicate event | Connector restart snapshot alırsa | `snapshot.mode=never` kullan |

### Connector Log

```bash
docker logs debate-app-kafka-connect -f
docker logs debate-app-kafka-connect 2>&1 | grep "user-outbox"
```

### Slot Durumu

```sql
SELECT slot_name, active, restart_lsn FROM pg_replication_slots;
```

---

## 9. Debezium Test Prosedürü

### 9.1 Otomatik Kontrol

```bash
./scripts/dev.sh test-debezium
```

Bu komut connector durumlarını, replication slot'ları ve outbox tablolarını kontrol eder.

### 9.2 Manuel E2E Test (Adım Adım)

**Ön koşul:** `./scripts/dev.sh up` ile tüm sistem çalışıyor olmalı.

#### Test 1: User Created Event

```bash
# 1. User register
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{
    "firstName":"Test",
    "lastName":"User",
    "email":"test@test.com",
    "userName":"testuser",
    "password":"Test1234!"
  }'

# 2. Outbox tablosunu kontrol et
docker exec debate-app-postgres-user psql -U admin -d user_db \
  -c "SELECT id, aggregateid, payload_type, created_at FROM outbox_events"

# Beklenen: 1 satır, event_type=USER_CREATED, payload_type=com.founder.userservice.event.user.UserCreatedEvent

# 3. Replication slot'u kontrol et
docker exec debate-app-postgres-user psql -U admin -d user_db \
  -c "SELECT slot_name, active, restart_lsn FROM pg_replication_slots"

# Beklenen: debezium_user slot'u active=true

# 4. AKHQ → http://localhost:8084 → Topics → user.events
# Beklenen: 1 mesaj, key=userId, __TypeId__ ve __EventId__ header'ları mevcut

# 5. debate-service consumer log'unu kontrol et
# debate-service log'larında: "Syncing UserCreatedEvent for userId=..." görmeli
```

#### Test 2: Debate Created Event

```bash
# 1. Login ol (register'dan gelen response'daki token)
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/authenticate \
  -H "Content-Type: application/json" \
  -d '{"email":"test@test.com","password":"Test1234!"}' | grep -o '"token":"[^"]*"' | cut -d'"' -f4)

# 2. Debate oluştur
curl -X POST http://localhost:8080/api/v1/debates \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer $TOKEN" \
  -d '{
    "title":"Test Debate",
    "description":"Test description",
    "format":"ONE_VS_ONE",
    "visibility":"PUBLIC",
    "language":"en",
    "durationMinutes":60
  }'

# 3. Outbox tablosunu kontrol et
docker exec debate-app-postgres-debate psql -U admin -d debate_db \
  -c "SELECT id, aggregateid, payload_type, created_at FROM outbox_events"

# 4. AKHQ → Topics → debate.events → mesaj kontrol

# 5. MongoDB'yi kontrol et
docker exec debate-app-mongodb mongosh debate_db --eval \
  "db.debate_sessions.find({}, {debateId:1, status:1})"
```

#### Test 3: Connector Sağlık Kontrolü

```bash
# Connector durumu
curl -s http://localhost:8083/connectors/user-outbox-connector/status
curl -s http://localhost:8083/connectors/debate-outbox-connector/status

# Task durumu (RUNNING olmalı)
curl -s http://localhost:8083/connectors/user-outbox-connector/tasks/0/status

# Connector config'i görüntüle
curl -s http://localhost:8083/connectors/user-outbox-connector/config
```

### 9.3 Başarısız Senaryo Testleri

| Senaryo | Test | Beklenen |
|---------|------|----------|
| Connector crash | `docker stop debate-app-kafka-connect` → `docker start debate-app-kafka-connect` | Connector auto-recover, event'ler akmaya devam eder |
| PG restart | `docker restart debate-app-postgres-user` | Slot active=false → true, Debezium WAL'dan okumaya devam |
| Connect restart sonrası duplicate yok | Connect durdur → servis event üret → Connect başlat | Event'ler sıralı gelir, duplicate yok (WAL offset yönetimi) |
| Outbox cleanup | 1 saatten eski event'ler | OutboxCleanupScheduler temizler, Debezium zaten okumuş |

### 9.4 Connector Sorun Giderme

```bash
# Connector log
docker logs debate-app-kafka-connect -f --since 5m

# Connector sil ve yeniden oluştur
curl -X DELETE http://localhost:8083/connectors/user-outbox-connector

# Connector'lar artık docker compose up ile otomatik deploy edilir. Manuel deploy için:
bash scripts/deploy-connectors.sh

# PG replication slot durumu
docker exec debate-app-postgres-user psql -U admin -d user_db \
  -c "SELECT slot_name, active, restart_lsn, confirmed_flush_lsn FROM pg_replication_slots"

# Stuck slot temizleme (dikkatli kullan)
docker exec debate-app-postgres-user psql -U admin -d user_db \
  -c "SELECT pg_drop_replication_slot('debezium_user')"
```

---

## 10. Veri Akışı

```
user-service outbox                     debate-service outbox                 file-service outbox
        │                                        │                                  │
        ├─ user.events                           ├─ debate.events                   ├─ profile-picture.events
        ├─ social.events                          │   ├─ debate-mongo-sync           └─ club-banner.events
        └─ club.events                            │   ├─ debate-cache-sync                    │
             │                                    │   ├─ debate-websocket-sync                └─ user-service profile/club sync
             ├─ debate-user/social/club sync      │   ├─ debate-livekit-sync
             ├─ file-user/club sync               │   └─ debate-reaction-sync
             └─ notification-social/club sync    └─ notification-debate-sync

  Cleanup: OutboxCleanupScheduler @Scheduled saatlik
```
