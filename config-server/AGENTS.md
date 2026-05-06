# AGENTS.md — config-server

> Port: 8888 | Package: `com.founder.configserver` | Profile: native

---

## Responsibility

Centralized configuration for all services. Native file-based (no Git backend).

---

## Config Files

```
src/main/resources/configs/
├── application.yml        ← Shared config (Kafka, JWT secret, gateway secret, MongoDB/Redis hosts, Eureka client)
├── api-gateway.yml        ← Routes (lb://user-service, lb://debate-service)
├── user-service.yml       ← Port 8081, user_db, Flyway, MailDev
├── debate-service.yml     ← Port 8088, debate_db, MongoDB, Redis TTLs
└── eureka-server.yml      ← Port 8761, self-preservation disabled
```

---

## Rules

- Services import config via `spring.config.import: configserver:${CONFIG_SERVER_URL}`
- Local `application.yml` in each service contains ONLY `spring.application.name` + `spring.config.import`
- Sensitive values (JWT secret, gateway secret) from `.env` via Docker/OS env vars
- Never commit secrets to config files — use `${ENV_VAR}` placeholders
