# AGENTS.md — eureka-server

> Port: 8761 | Package: `com.founder.eureka`

---

## Responsibility

Netflix Eureka service discovery. All services register as clients with `@EnableDiscoveryClient`.

---

## Config

From config-server (`configs/eureka-server.yml`):
- Port 8761
- Self-preservation disabled (dev-friendly)
- Registry fetch interval: 5s
- Eureka client registers with itself

---

## Rules

- API Gateway uses `lb://service-name` for dynamic routing via Eureka
- Services register with `spring.application.name` as service ID
- Eureka server imports own config from config-server like all other services
