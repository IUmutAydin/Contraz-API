# AGENTS.md — api-gateway

> Port: 8080 | Package: `com.founder.gateway` | Framework: Spring Cloud Gateway (WebFlux)
> DB yok, controller yok — sadece filter-based

---

## 1. Kurallar

- JWT validation burada yapılır, downstream servislerde yapılmaz
- `/api/v1/auth/` route'larına JWT kontrolü uygulanmaz — direkt user-service'e iletilir; `/swagger-ui`, `/v3/api-docs`, `/actuator` da skip listesinde
- Header enrichment: JWT `sub` değerinden `X-User-Id`; ayrıca `X-User-Roles`, `X-Gateway-Secret`
- Downstream servisler sadece X-Gateway-Secret'ı doğrular

---

## 2. Servis Dizin Yapısı

```text
com.founder.gateway/
├── GatewayApplication.java           ← Main class
├── config/
│   ├── SecurityConfig.java           ← WebFlux security (stateless, session yok) + corsConfigurationSource() (CORS burada)
│   ├── RouteConfig.java              ← RouteLocator bean'leri — tüm lb:// route tanımları kod tarafında
│   ├── LuaScriptConfig.java          ← Rate limit Lua script bean (resources/scripts/rate_limit.lua)
│   └── RedisConfig.java              ← ReactiveStringRedisTemplate bean
├── security/
│   └── JwtService.java               ← JWT parse + validate (jjwt 0.12.6)
├── filter/
│   └── JwtAuthenticationFilter.java  ← WebFilter @Order(1): JWT → header enrichment
├── error/
│   ├── ExceptionResponse.java        ← Canonical gateway error response record
│   ├── GatewayErrorCodes.java         ← Gateway error code catalog
│   ├── ErrorResponseFactory.java     ← Canonical response body factory
│   └── ErrorResponseWriter.java       ← Reactive JSON response writer
└── ratelimit/
    ├── RateLimitProperties.java      ← @ConfigurationProperties — route bazlı limit tanımları
    ├── RateLimitService.java         ← Redis Lua script ile fixed window counter
    └── RateLimiterFilter.java        ← WebFilter @Order(2): rate limit kontrolü

src/main/resources/
└── scripts/
    └── rate_limit.lua               ← Fixed window counter Lua script (INCR + conditional EXPIRE)
```

### Routes

| Route | Target | Auth |
|-------|--------|------|
| `/api/v1/auth/**` | `lb://user-service` | Public |
| `/api/v1/user/**` | `lb://user-service` | JWT required |
| `/api/v1/users/**` | `lb://user-service` | JWT required |
| `/api/v1/clubs/**` | `lb://user-service` | JWT required |
| `/api/v1/debates/**` | `lb://debate-service` | JWT required |
| `/api/v1/presence/**` | `lb://debate-service` | JWT required |
| `/api/v1/admin/moderation/content/debates/**` | `lb://debate-service` | JWT required (moderation içerik aksiyonu; admin route'tan önce tanımlı) |
| `/api/v1/admin/**` | `lb://user-service` | JWT required (admin/moderation route'ları) |
| `/api/v1/files/**` | `lb://file-service` | JWT required |
| `/api/v1/notifications/**` | `lb://notification-service` | JWT required |
| `/ws/notifications`, `/ws/notifications/**` | `lb://notification-service/api/v1/ws/**` | JWT required via Authorization Bearer (notification STOMP WebSocket + SockJS proxy) |
| `/ws/debate`, `/ws/debate/**` | `lb://debate-service/api/v1/ws/debate/**` | JWT required via Authorization Bearer (STOMP WebSocket + SockJS proxy) |
| `/v3/api-docs/user` | `lb://user-service/api/v1` | Public |
| `/v3/api-docs/debate` | `lb://debate-service/api/v1` | Public |
| `/v3/api-docs/file` | `lb://file-service/api/v1` | Public |
| `/v3/api-docs/notification` | `lb://notification-service/api/v1` | Public |
| `/swagger-ui/**` | Gateway (springdoc) | Public |

---

## 3. Teknolojiler

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Cloud Gateway | WebFlux | Reactive gateway |
| jjwt | 0.12.6 | JWT parse + validate |
| springdoc-openapi | 3.0.2 | Swagger UI aggregation |
| Eureka Client | — | Service discovery (lb://) |
| Redis (Reactive) | 8 (docker image redis:8.10.3) | Rate limit — fixed window counter |

---

## 4. Servis İçeriği Hakkında Özet

API Gateway; JWT validation, header enrichment, rate limiting, Swagger aggregation ve routing yapar. WebFlux tabanlı (reactive), stateless session. `JwtAuthenticationFilter`(@Order(1)) her request'i yakalar: `/api/v1/auth/`, `/swagger-ui`, `/v3/api-docs`, `/actuator` → skip, diğerleri → JWT validate → header ekle → downstream'a ilet. `RateLimiterFilter`(@Order(2)) JWT filter sonrası çalışır: route bazlı rate limit kontrolü yapar, aşılırsa `429 Too Many Requests` döner. Routing Eureka-based load balancing ile (route tanımları `RouteConfig.java` içindeki `RouteLocator` bean'leridir). `gateway.jwt.enabled` @ConditionalOnProperty flag'i JwtAuthenticationFilter + SecurityConfig ikisini de kapat/açar (varsayılan `true`).

**Swagger:** Gateway'deki tek Swagger UI (`/swagger-ui.html`) user-service, debate-service, file-service ve notification-service endpoint'lerini aggregated gösterir. Her servis kendi `/v3/api-docs/{name}` endpoint'ini expose eder.

### Authentication Flow

```
Request → JwtAuthenticationFilter (@Order(1)):
    1. Authorization: Bearer <token> kontrolü
    2. /api/v1/auth/, /swagger-ui, /v3/api-docs, /actuator → JWT skip, direkt ilet
    3. JwtService.parseToken() → sub içindeki pozitif Integer userId ve authorities çıkar
    4. Request mutate: X-User-Id, X-User-Roles, X-Gateway-Secret ekle; istemciden gelen email header'ını kaldır
    5. Downstream servis'e ilet

Request → RateLimiterFilter (@Order(2)):
    1. gateway.rate-limit.enabled == false → skip
    2. Path'i configured route pattern'leri ile eşleştir (AntPathMatcher), örtüşen eşleşmelerde en spesifik pattern'i seç
    3. Eşleşme yoksa → skip (filter catch-all limit uygulamaz)
    4. Key resolve: USER → X-User-Id header, IP → X-Forwarded-For / remote address
    5. Redis Lua script: INCR + conditional EXPIRE → fixed window counter
    6. count <= capacity → allow, count > capacity → 429 + Retry-After header
```

### Rate Limiter

**Algoritma:** Fixed window counter (Redis Lua script ile atomik)

Script: `src/main/resources/scripts/rate_limit.lua` — `LuaScriptConfig` bean olarak inject eder, `RateLimitService` constructor injection ile kullanır (hardcoded script yok, debate-service pattern'ı ile aynı).

**Redis key yapısı:** `ratelimit:{key}:{route}` — `ratelimit:` prefix'i debate-service'in `presence:`, `cache:` key'leriyle izole.

**Config-driven:** Tüm limitler config-server'dan (`gateway.rate-limit.routes.<name>`) yönetilir; config 11 route pattern (auth, user, users, clubs, debate, presence, websocket, file, notifications, swagger, api-docs) tanımlar ve catch-all pattern yoktur — kod değişikliği gerekmez.

> Uyarı: `/api/v1/admin/**` şu an hiçbir rate-limit pattern'i ile eşleşmez; admin/moderation çağrıları limitsiz kalır (bilinen eksik).

| Route | Capacity | Refill (s) | Key Strategy | Açıklama |
|-------|----------|------------|-------------|----------|
| auth | 30 | 60 | IP | Brute-force koruması, JWT yok |
| user | 600 | 60 | USER | Profil CRUD, generous |
| users | 600 | 60 | USER | Kullanıcı arama ve yönetim endpoint'leri |
| clubs | 300 | 60 | USER | Club profil ve membership endpoint'leri |
| debate | 600 | 60 | USER | Debate CRUD, generous |
| presence | 300 | 60 | USER | Presence REST read, generous |
| websocket | 600 | 60 | USER | WebSocket handshake + SockJS transport |
| file | 120 | 60 | USER | Presigned file işlemleri |
| notifications | 600 | 60 | USER | Notification inbox işlemleri |
| swagger | 120 | 60 | IP | Swagger UI |
| api-docs | 120 | 60 | IP | OpenAPI dokümanları |

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Durum |
|---------|-------|
| WebSocket proxy | ✅ Tamamlandı — notification `/ws/notifications/**`, debate `/ws/debate/**` route'ları ilgili servislere gider |
| Swagger auth | ✅ Swagger UI'da JWT ile authorize desteği |

---

## 5.1 Prod İçin Rate Limit Checklist

| # | Konu | Açıklama |
|---|------|----------|
| 1 | **Redis managed servis** | ElastiCache / Upstash / Redis Cloud. Rate-limit için ayrı DB numarası (`database: 1`) veya ayrı instance — cache flush rate-limit'i etkilememeli |
| 2 | **Limit değerleri** | Cömert başlangıç baseline'ı: auth 30/60s, user/users 600/60s, debate 600/60s, presence 300/60s; gerçek trafik ve load test sonrası daraltılabilir |
| 3 | **X-Forwarded-For** | Prod'da load balancer/CDN arkasında IP extraction `X-Forwarded-For` header'ından yapılmalı — mevcut kod destekliyor |
| 4 | **Secrets** | `gateway.secret`, `JWT_SECRET` env'den vault/secrets manager'a taşınacak |
| 5 | **Monitoring** | 429 response'larına Micrometer + Prometheus metric, alert tanımla |
| 6 | **Config refresh** | Limit değerleri runtime'da değiştirilebilir olmalı → config-server refresh veya Redis'te tut (`ratelimit:config:*`) |
| 7 | **CDN katmanı** | Cloudflare/Nginx ön katman → global rate limit (IP bazlı DDoS koruması), gateway → user bazlı business logic koruması |
| 8 | **Multi-instance** | Redis zaten distributed — birden fazla gateway pod aynı Redis'i kullanır, sticky session gerekmez |

---

## 6. Test Özeti ve Eksik Kısımlar

**33 test (26 unit [7 sınıf] + 7 IT [2 sınıf])** — 0 failure. Gateway unit testleri JWT, route/filter, rate-limit ve canonical error response davranışlarını doğrular. Redis-backed rate-limit integration kapsamı ayrıca genişletilebilir.

| Test Türü | Kapsam |
|-----------|--------|
| Unit | JwtService (parse, validate, extract), JwtAuthenticationFilter (auth/non-auth routes), RateLimiterFilter (limit exceeded/allowed/disabled), RateLimitService (Lua script) |
| Integration | Full request flow: JWT → rate limit → header enrichment → downstream routing, Redis-backed rate limit IT |

---

## 7. Güncel Sorunlar ve Buglar

| # | Sorun | Öncelik |
|---|-------|---------|
| 1 | `/api/v1/admin/**` hiçbir rate-limit pattern'i ile eşleşmüyor — admin/moderation çağrıları limitsiz (mirror: Rate Limiter bölümündeki uyarı) | LOW |
| 2 | Metrics (Prometheus) ve tracing (OTLP/Grafana Alloy) hattı mevcut; başarılı izleme zinciri için alarm tanımlı değil — alerting sonraki aşama | MEDIUM |
