# AGENTS.md — config-server

> Port: 8888 | Package: `com.founder.configserver` | Profile: native

---

## 1. Kurallar

- Servisler config'i `spring.config.import: configserver:${CONFIG_SERVER_URL}` ile alır
- Her servisin local `application.yml` dosyasında SADECE `spring.application.name` + `spring.config.import` bulunur
- Hassas değerler `.env` üzerinden Docker/OS env vars ile gelir
- Config dosyalarına asla secret commit edilmez — `${ENV_VAR}` placeholder kullanılır

---

## 2. Servis Dizin Yapısı

```
com.founder.configserver/
└── ConfigServerApplication.java      ← @EnableConfigServer

src/main/resources/
├── application.yml                   ← Server port, native profile
└── configs/
    ├── application.yml               ← Shared: Kafka, JWT secret, gateway secret, MongoDB/Redis hosts, Eureka
    ├── api-gateway.yml               ← Routes, rate limit config, WS proxy
    ├── user-service.yml              ← Port 8081, user_db, Flyway, MailDev, actuator
    ├── user-service-prod.yml         ← Production overrides
    ├── debate-service.yml            ← Port 8088, debate_db, MongoDB, Redis TTLs, Kafka, actuator
    ├── file-service.yml              ← Port 8082, file_db, Flyway, S3 config, cleanup scheduling, actuator
    ├── file-service-dev.yml          ← Dev: localhost PG (5434), MinIO defaults
    ├── notification-service.yml      ← Port 8090, notification_db, Flyway, Kafka, WebSocket, actuator
    ├── eureka-server.yml             ← Port 8761, self-preservation disabled
    └── api-gateway-prod.yml          ← Production gateway overrides
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Spring Cloud Config Server | Merkezi konfigürasyon (native dosya tabanlı) |

---

## 4. Servis İçeriği Hakkında Özet

Merkezi konfigürasyon servisi. Tüm servisler config'lerini buradan alır. Native dosya tabanlı (Git backend yok). `configs/` dizininde servis bazlı YAML dosyaları bulunur. Shared değerler (JWT secret, Kafka broker, Eureka URL) `application.yml`'da, servis bazlı değerler kendi dosyalarında.

Club feature için Kafka type mapping'leri aggregate/event tiplerine göre config dosyalarında tutulur: user-service `club.events` üretir; debate-service, file-service ve notification-service ilgili `club.events` consumer mapping'lerini kullanır. Profile picture ve Club banner bridge'leri sırasıyla `profile-picture.events` ve `club-banner.events` topic'lerine ayrılır. Gateway config'i Club ve notification route'larını, ayrıca route bazlı Redis fixed-window rate limitlerini tanımlar; limit aşımında uygulamaya ulaşmadan `429 Too Many Requests` ve `Retry-After` döner.

---

## 5. Uygulanması Planlanan Kısımlar

Yok.

---

## 6. Test Özeti ve Eksik Kısımlar

Test yok. Passthrough servis olduğu için öncelik düşük.

---

## 7. Güncel Sorunlar ve Buglar

Yok.
