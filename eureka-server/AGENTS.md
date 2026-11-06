# AGENTS.md — eureka-server

> Port: 8761 | Package: `com.founder.eureka`

---

## 1. Kurallar

- API Gateway `lb://service-name` formatında Eureka-based dynamic routing kullanır
- Servisler `spring.application.name` ile service ID olarak kaydolur
- Eureka server da config-server'dan kendi config'ini alır

---

## 2. Servis Dizin Yapısı

```
com.founder.eureka/
└── EurekaServerApplication.java      ← @EnableEurekaServer

src/main/resources/
├── application.yml                   ← spring.application.name
└── application-prod.yml              ← required spring.config.import → config-server
```

---

## 3. Teknolojiler

| Teknoloji | Kullanım |
|-----------|----------|
| Netflix Eureka | Service discovery |

---

## 4. Servis İçeriği Hakkında Özet

Netflix Eureka service discovery. `@EnableDiscoveryClient` user-service, debate-service, notification-service ve api-gateway application sınıflarında açıkça bulunur; file-service annotation kullanmaz ve classpath tabanlı auto-registration ile kaydolur. Dev ortamında self-preservation disabled. Shared config'te (`config-server configs/application.yml`) `registry-fetch-interval-seconds: 10`; api-gateway.yml bu değeri kendi tarafında 5s'e override eder. Server tarafında resolution cache/eviction interval'i 5s'tir (`response-cache-update-interval-ms: 5000`, `eviction-interval-timer-in-ms: 5000` — eureka-server.yml). Config-server'dan ayarları alır.

---

## 5. Uygulanması Planlanan Kısımlar

Yok.

---

## 6. Test Özeti ve Eksik Kısımlar

Yok.

---

## 7. Güncel Sorunlar ve Buglar

Yok.
