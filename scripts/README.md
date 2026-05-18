# scripts/ — Development Scripts

> Tüm komutlar proje root'undan (`C:\Debate-App`) çalıştırılır.

---

## Gereksinimler

| Araç | Kontrol |
|------|---------|
| Docker Desktop | `docker --version` |
| Git Bash | `git --version` |

---

## Komutlar

### Full Stack

```bash
bash scripts/dev.sh up                 # Her şeyi başlat (infra + servisler)
bash scripts/dev.sh down               # Her şeyi durdur
bash scripts/dev.sh infra-reset        # Volume'ları silip sıfırdan başlat
```

### Infrastructure Only

```bash
bash scripts/dev.sh infra-up           # Sadece altyapı (DB, Kafka, Redis, vb.)
bash scripts/dev.sh infra-status       # Durum kontrolü
```

### Servisler

```bash
bash scripts/dev.sh rebuild            # Tüm servisleri yeniden build + restart
bash scripts/dev.sh rebuild user-service    # Tek servis yeniden build + restart
bash scripts/dev.sh rebuild debate-service
bash scripts/dev.sh rebuild api-gateway
bash scripts/dev.sh rebuild config-server
bash scripts/dev.sh rebuild eureka-server
```

### Loglar

```bash
bash scripts/dev.sh logs                        # Tüm servis logları
bash scripts/dev.sh logs user-service           # Tek servis logları
bash scripts/dev.sh logs debate-service
bash scripts/dev.sh logs api-gateway
```

### Debezium Test

```bash
bash scripts/dev.sh test-debezium
```

---

## Port Haritası

| Servis | Port | Erişim |
|--------|------|--------|
| API Gateway | 8080 | Public |
| Eureka | 8761 | Public (dev) |
| PostgreSQL (user) | 5432 | Infra |
| PostgreSQL (debate) | 5433 | Infra |
| MongoDB | 27017 | Infra |
| Redis | 6379 | Infra |
| Kafka | 29092 | Infra |
| Kafka Connect | 8083 | Infra |
| AKHQ | 8084 | Infra |
| MailDev | 1080 | Infra |

**Dışarıya kapalı:** config-server, user-service, debate-service — sadece internal Docker network.

---

## Kod Değişikliği Sonrası

```bash
# Tek servis değiştiyse:
bash scripts/dev.sh rebuild user-service

# Birden fazla değiştiyse:
bash scripts/dev.sh rebuild all
```

`rebuild` komutu `docker compose build` + `up -d` yapar. Kaynak kod değişikliği Docker image'a yansır, container restart eder.
