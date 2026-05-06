# AGENTS.md — api-gateway

> Port: 8080 | Package: `com.founder.gateway` | Framework: Spring Cloud Gateway (WebFlux)
> No DB, no controllers — filter-based only

---

## Responsibility

1. **JWT validation** — HMAC-SHA256, extracts claims (subject=email, userId, authorities)
2. **Header enrichment** — adds `X-User-Id`, `X-User-Email`, `X-User-Roles`, `X-Gateway-Secret`
3. **Routing** — Eureka-based load balancing (`lb://user-service`, `lb://debate-service`)
4. **CORS** — origin control via CorsConfig

---

## Package Structure

```
com.founder.gateway/
├── config/
│   ├── SecurityConfig.java      ← WebFlux security (stateless, no session)
│   └── CorsConfig.java          ← CORS configuration
├── security/
│   └── JwtService.java          ← JWT parse + validate (jjwt 0.12.6)
└── filter/
    └── JwtAuthenticationFilter.java  ← WebFilter: JWT → headers
```

---

## Routes

Config via config-server (`configs/api-gateway.yml`):

| Route | Target | Auth |
|-------|--------|------|
| `/api/v1/auth/**` | `lb://user-service` | Public (no JWT check) |
| `/api/v1/user/**` | `lb://user-service` | JWT required |
| `/api/v1/debates/**` | `lb://debate-service` | JWT required |
| `/api/v1/presence/**` | `lb://debate-service` | JWT required |

---

## Authentication Flow

```
Request arrives → JwtAuthenticationFilter (WebFilter):
    1. Check Authorization: Bearer <token>
    2. If /auth/** path → skip JWT validation, forward as-is
    3. JwtService.parseToken(jwt) → extract email, userId, authorities
    4. Mutate request: add X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret
    5. Forward to downstream service
```

---

## Config

All config in config-server (`configs/api-gateway.yml`):
- Routes with Eureka-based URIs
- JWT secret from shared `application.yml`
- Gateway secret from shared `application.yml`
