---
name: gateway-jwt
description: Implement or review JWT parsing, validation, public-path handling, header enrichment, routing, and WebSocket proxy authentication in api-gateway. Use only for gateway-side JWT concerns.
---

# Gateway JWT

## Scope
api-gateway only (`com.founder.gateway`, Spring Cloud Gateway WebFlux, package
`api-gateway/src/main/java/com/founder/gateway/`). Real anchors:

- `filter/JwtAuthenticationFilter.java` — `@Component @Order(1)`,
  `@ConditionalOnProperty(name = "gateway.jwt.enabled", ...)`
- `security/JwtService.java` — parse + validate (jjwt 0.12.6), no issuance here
- `config/RouteConfig.java` — `RouteLocator` bean
- `ratelimit/RateLimiterFilter.java` — `@Component @Order(2)`
- `ratelimit/RateLimitService.java` + `ratelimit/RateLimitProperties.java` + Lua
  `resources/scripts/rate_limit.lua` (registered by `config/LuaScriptConfig.java`)
- `error/GatewayErrorCodes.java`, `error/ErrorResponseFactory.java`,
  `error/ErrorResponseWriter.java`

## WebFlux filter chain (order matters)

1. **`JwtAuthenticationFilter` (`@Order(1)`)** — public skips before validation:
   `/api/v1/auth/`, `/swagger-ui`, `/v3/api-docs`, `/actuator`.
   Missing/invalid `Authorization: Bearer` → `AUTHENTICATION_REQUIRED(700)` /
   `INVALID_TOKEN(701)` via `ErrorResponseWriter`. On success it mutates the request:

```java
ServerWebExchange mutated = exchange.mutate()
        .request(builder -> builder.headers(headers -> {
            headers.set("X-User-Id", userId.toString());        // client identity headers are removed first
            headers.set("X-User-Roles", roles);
            headers.set("X-Gateway-Secret", gatewaySecret);
        }))
        .build();
```

   `userId` is a positive Integer extracted from JWT `sub`; `roles` is the
   comma-joined `authorities` claim. **No email is forwarded downstream and there is
   nothing the gateway adds for identity besides the three headers above** — the
   email-type header is explicitly removed (see `JwtAuthenticationFilter.filter`).
2. **`RateLimiterFilter` (`@Order(2)`)** — runs after JWT so `X-User-Id` exists.
   AntPathMatcher picks the most specific configured pattern; key resolution:
   `USER` strategy reads `X-User-Id` (falls back to IP), IP strategy reads
   `CF-Connecting-IP` → `X-Forwarded-For` → remote address. `rate_limit.lua` does the
   atomic fixed-window `INCR` + conditional `EXPIRE`. Over limit → HTTP 429 body
   `RATE_LIMIT_EXCEEDED(710)` **plus `Retry-After: <refillSeconds>`**. Disabled by
   config → passes through. Redis key scheme: `ratelimit:{key}:{route}` — a keyspace
   that belongs exclusively to the gateway (`redis-cache` skill forbids reuse).
3. **Routing (`config/RouteConfig.java`)** — see table.

## Routes (source of truth)

| Route id | Path | Target / rewrite |
|----------|------|-------------------|
| user-service-auth | `/api/v1/auth/**` | `lb://user-service` |
| user-service | `/api/v1/user/**`, `/api/v1/users/**` | `lb://user-service` |
| user-service-clubs | `/api/v1/clubs/**` | `lb://user-service` |
| debate-service-admin-moderation | `/api/v1/admin/moderation/content/debates/**` | `lb://debate-service` |
| user-service-moderation | `/api/v1/admin/**` | `lb://user-service` |
| debate-service | `/api/v1/debates/**`, `/api/v1/presence/**` | `lb://debate-service` |
| ws-notification-service | `/ws/notifications`, `/ws/notifications/**` | rewrite `/ws/notifications(?<segment>/?.*)` → `/api/v1/ws${segment}`, `lb://notification-service` |
| ws-debate-service | `/ws/debate`, `/ws/debate/**` | `prefixPath("/api/v1")`, `lb://debate-service` |
| file-service | `/api/v1/files/**` | `lb://file-service` |
| notification-service | `/api/v1/notifications/**` | `lb://notification-service` |
| api-docs routes | `/v3/api-docs/{user,file,notification,debate}` | per-service rewrite |

`/ws/**` upgrades are authenticated like REST (Bearer JWT). The gateway holds no STOMP
or session state; downstream interceptors take over (`websocket-stomp` skill).

## JwtService rules

- jjwt 0.12.6; parse/validate + claim extraction only. Token **issuance** lives in
  user-service's own `security/JwtService` (`/auth/authenticate` flow) — never cross-wire.
- Secrets from config (`gateway.secret`, `JWT_SECRET`), never literals.
- Claim/schema changes require updating the four downstream `HeaderAuthFilter` copies
  and both `UserPrincipal`-shaped contracts (no email field downstream — `header-auth-filter` skill).

## Error contract + rate limits

`error/GatewayErrorCodes.java` is the only gateway code source (700/701/710). Defaults
already codified for routes (auth 30/60s IP; user/users 600; clubs 300; debate 600;
presence 300; websocket 600; file 120; notifications 600; swagger/api-docs/catch-all
120 — capacity/refill per `RateLimitProperties`). Production checklist (Redis isolation,
metrics, X-Forwarded-For) belongs to `api-gateway/AGENTS.md`, not to skills.

## Tests

Gateway unit tests under `api-gateway/src/test` cover JwtService parse/validate,
both filters (allow/deny/429/disabled), and Lua service — naming and run commands in
the `test-pattern` skill; Redis-backed rate-limit verification via the reactive
RedisTestContainer pattern of that service.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| JWT filter | `api-gateway/src/main/java/com/founder/gateway/filter/JwtAuthenticationFilter.java` |
| JWT parse/validate | `api-gateway/src/main/java/com/founder/gateway/security/JwtService.java` |
| Routes | `api-gateway/src/main/java/com/founder/gateway/config/RouteConfig.java` |
| Rate limit | `api-gateway/src/main/java/com/founder/gateway/ratelimit/RateLimiterFilter.java`, `RateLimitService.java`, `RateLimitProperties.java` |
| Lua script | `api-gateway/src/main/resources/scripts/rate_limit.lua` (beaned by `config/LuaScriptConfig.java`) |
| Reactive Redis | `api-gateway/src/main/java/com/founder/gateway/config/RedisConfig.java` |
| Error layer | `api-gateway/src/main/java/com/founder/gateway/error/` — `GatewayErrorCodes.java`, `ExceptionResponse.java`, `ErrorResponseFactory.java`, `ErrorResponseWriter.java` |
| Gateway security config | `api-gateway/src/main/java/com/founder/gateway/config/SecurityConfig.java` |
| Config files | `api-gateway/src/main/resources/application.yml`, `application-prod.yml` |

Rate-limit defaults (transcribed from `api-gateway/AGENTS.md`, config-driven in
`gateway.rate-limit.routes.<name>`): auth 30/60s IP; user + users + debate + websocket +
notifications 600/60s USER; clubs + presence 300/60s USER; file + swagger + api-docs +
catch-all 120/60s (swagger/api-docs/catch-all IP keyed, rest USER).

## Common failure modes (reject in review)

- Adding identity headers beyond `X-User-Id` / `X-User-Roles` / `X-Gateway-Secret`, or
  trusting any client-supplied identity header — the email-type header is explicitly
  removed in `JwtAuthenticationFilter` (verified in the mutate block).
- Issuing or re-signing tokens in the gateway — `JwtService` here is parse/validate only.
- Blocking the WS proxy routes from JWT (`/ws/debate/**`, `/ws/notifications/**`) or
  passing them around the filter unchecked.
- Hardcoding capacity/refill values, or putting the rate-limit counter into the
  debate/user keyspaces (`ratelimit:` belongs to the gateway alone).
- New routes whose path patterns shadow the public doc routes or skip the
  most-specific-match assumption `RateLimiterFilter` builds on.
- Writing gateway-level errors with codes other than the registered
  `GatewayErrorCodes` set (700/701/710).
- Mutating the request after `RateLimiterFilter` (ordering is `@Order(1)` JWT →
  `@Order(2)` limiter).
