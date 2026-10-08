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

Netflix Eureka service discovery. Tüm servisler `@EnableDiscoveryClient` ile kaydolur. Dev ortamında self-preservation disabled, registry fetch interval 5s. Config-server'dan ayarları alır.

---

## 5. Uygulanması Planlanan Kısımlar

Yok.

---

## 6. Test Özeti ve Eksik Kısımlar

Yok.

---

## 7. Güncel Sorunlar ve Buglar

Yok.
