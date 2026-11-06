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
    ├── application.yml               ← Shared: Kafka, JWT secret, gateway secret, MongoDB/Redis hosts, Eureka, observability (otlp/metrics)
    ├── api-gateway.yml               ← server/eureka/springdoc/rate-limit + gateway jwt/secret; route tanımları YOK (RouteConfig.java)
    ├── user-service.yml              ← Port 8081, user_db, Flyway, mail, actuator, oauth.*/legal-documents.*, Kafka type mappings
    ├── user-service-prod.yml         ← Production overrides
    ├── debate-service.yml            ← Port 8088, debate_db, MongoDB, Redis TTLs, Kafka, actuator
    ├── file-service.yml              ← Port 8082, file_db, Flyway, S3 config, cleanup scheduling, actuator
    ├── notification-service.yml      ← Port 8090, notification_db, Flyway, Kafka, WebSocket, retention, actuator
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

Kafka type mapping'leri aggregate/event tiplerine göre config dosyalarında tutulur: user-service `club.events` üretir; debate-service, file-service ve notification-service ilgili `club.events` consumer mapping'lerini kullanır. Profile picture ve Club banner bridge'leri sırasıyla `profile-picture.events` ve `club-banner.events` topic'lerine ayrılır; user-service.yml type mappings dosyada ayrıca `ModerationReportCreatedEvent` (moderation bridge) ile file-service'ten gelen `ProfilePictureDeletedEvent` ve `ClubBannerDeletedEvent` inbound kayıtlarını içerir. user-service.yml içinde `oauth.*` (Google/Apple provider credentials + revocation encryption key) ve `legal-documents.*` (belge versiyon/url + require-acceptance toggle) ayarları vardır. Gateway route'ları config'te TANIMLANMAZ: api-gateway route'ları `RouteConfig.java` içindeki RouteLocator bean'leri olarak kod tarafında tutulur; api-gateway.yml yalnız server/eureka/springdoc/rate-limit/gateway secret değerlerini içerir ve route bazlı Redis fixed-window rate limitleri tanımlar; limit aşımında uygulamaya ulaşmadan `429 Too Many Requests` ve `Retry-After` döner.

---

## 5. Uygulanması Planlanan Kısımlar

Yok.

---

## 6. Test Özeti ve Eksik Kısımlar

Test yok. Passthrough servis olduğu için öncelik düşük.

---

## 7. Güncel Sorunlar ve Buglar

Yok.
