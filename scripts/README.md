# scripts/ — Development Scripts

> Tüm komutlar proje root'undan (`C:\Debate-App`) çalıştırılır.

## Gereksinimler

| Araç | Kontrol |
|------|---------|
| Docker Desktop | `docker --version` |
| Git Bash | `git --version` |

---

## Komutlar

### Full Stack

```bash
bash scripts/dev.sh up          # Her şeyi başlat (infra + servisler)
bash scripts/dev.sh down        # Her şeyi durdur
```

### Infrastructure

```bash
bash scripts/dev.sh infra-up    # Sadece altyapı (DB, Kafka, Redis, Debezium)
bash scripts/dev.sh infra-down  # Altyapıyı durdur
bash scripts/dev.sh infra-status # Durum kontrolü
bash scripts/dev.sh infra-reset # Volume'ları silip sıfırdan başlat
```

### Services (infra çalışıyor olmalı)

```bash
bash scripts/dev.sh svc-up                # Tüm servisleri başlat
bash scripts/dev.sh svc-restart           # Tüm servisleri restart (rebuild yok)
bash scripts/dev.sh svc-restart user-service  # Tek servis restart
bash scripts/dev.sh svc-reset             # Tüm servisleri yeniden build + restart
bash scripts/dev.sh svc-reset user-service    # Tek servis yeniden build + restart
```

### Loglar

```bash
bash scripts/dev.sh logs                  # Tüm servis logları
bash scripts/dev.sh logs debate-service   # Tek servis logları
```

### Debezium

```bash
bash scripts/dev.sh test-debezium         # E2E Debezium CDC test
```

---

## Ne Zaman Ne Kullanılır?

### `svc-restart` vs `svc-reset` vs `infra-reset`

| Senaryo | Komut | Açıklama |
|---------|-------|----------|
| Servis loglarında hata var, kod değişmedi | `svc-restart <svc>` | Container'ı yeniden başlatır, rebuild yok |
| Kod değişikliği yaptın (Java, config, vb.) | `svc-reset <svc>` | Docker image'ı sıfırdan build eder, container'ı yeniden oluşturur |
| Şema değişikliği (Flyway migration eklendi) | `svc-reset <svc>` | Image rebuild → migration uygulansın |
| PostgreSQL/MongoDB/Redis verisi bozuldu | `infra-reset` | Tüm volume'ları siler, sıfırdan başlatır |
| İlk kurulum / temiz başlangıç | `up` | Her şeyi sıfırdan ayağa kaldırır |
| Servis ayağa kalkmıyor, loglarda connection hatası | Önce `infra-status` → sonra `svc-restart` | Infra çalışmıyor olabilir |

### Genel Akış

```
İlk başlangıç:    up
Kod değişikliği:  svc-reset <svc>
Config hatası:    svc-restart <svc>
Veri sorunu:      infra-reset → svc-up
```

---

## Port Haritası

| Servis | Port | Erişim |
|--------|------|--------|
| API Gateway | 8080 | Public |
| Eureka | 8761 | Public (dev) |
| PostgreSQL (user) | 5432 | Infra |
| PostgreSQL (debate) | 5433 | Infra |
| PostgreSQL (file) | 5434 | Infra |
| MongoDB | 27017 | Infra |
| Redis | 6379 | Infra |
| Kafka | 29092 | Infra |
| Kafka Connect | 8083 | Infra |
| AKHQ | 8084 | Infra |
| MailDev | 1080 | Infra |
| MinIO Console | 9001 | Infra |
| MinIO API | 9000 | Infra |

**Dışarıya kapalı:** config-server, user-service, debate-service, file-service — sadece internal Docker network.
