# AGENTS.md — api-gateway

> Port: 8080 | Package: `com.founder.gateway` | Framework: Spring Cloud Gateway (WebFlux)
> DB yok, controller yok — sadece filter-based

---

## 1. Kurallar

- JWT validation burada yapılır, downstream servislerde yapılmaz
- `/auth/**` route'larına JWT kontrolü uygulanmaz — direkt user-service'e iletilir
- Header enrichment: `X-User-Id`, `X-User-Email`, `X-User-Roles`, `X-Gateway-Secret`
- Downstream servisler sadece X-Gateway-Secret'ı doğrular

---

## 2. Servis Dizin Yapısı

```
com.founder.gateway/
├── GatewayApplication.java           ← Main class
├── config/
│   ├── SecurityConfig.java           ← WebFlux security (stateless, session yok)
│   └── CorsConfig.java               ← CORS ayarları
├── security/
│   └── JwtService.java               ← JWT parse + validate (jjwt 0.12.6)
└── filter/
    └── JwtAuthenticationFilter.java  ← WebFilter: JWT → header enrichment
```

### Routes

| Route | Target | Auth |
|-------|--------|------|
| `/api/v1/auth/**` | `lb://user-service` | Public |
| `/api/v1/user/**` | `lb://user-service` | JWT required |
| `/api/v1/debates/**` | `lb://debate-service` | JWT required |
| `/api/v1/presence/**` | `lb://debate-service` | JWT required |
| `/v3/api-docs/user` | `lb://user-service/api/v1` | Public |
| `/v3/api-docs/debate` | `lb://debate-service/api/v1` | Public |
| `/swagger-ui/**` | Gateway (springdoc) | Public |

---

## 3. Teknolojiler

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Cloud Gateway | WebFlux | Reactive gateway |
| jjwt | 0.12.6 | JWT parse + validate |
| springdoc-openapi | 3.0.2 | Swagger UI aggregation |
| Eureka Client | — | Service discovery (lb://) |

---

## 4. Servis İçeriği Hakkında Özet

API Gateway; JWT validation, header enrichment, Swagger aggregation ve routing yapar. WebFlux tabanlı (reactive), stateless session. `JwtAuthenticationFilter` her request'i yakalar: `/auth/**`, `/swagger-ui/**`, `/v3/api-docs/**` → skip, diğerleri → JWT validate → header ekle → downstream'a ilet. Routing Eureka-based load balancing ile.

**Swagger:** Gateway'deki tek Swagger UI (`/swagger-ui.html`) user-service ve debate-service endpoint'lerini aggregated gösterir. Her servis kendi `/v3/api-docs/{name}` endpoint'ini expose eder.

### Authentication Flow

```
Request → JwtAuthenticationFilter:
    1. Authorization: Bearer <token> kontrolü
    2. /auth/**, /swagger-ui/**, /v3/api-docs/** → JWT skip, direkt ilet
    3. JwtService.parseToken() → email, userId, authorities çıkar
    4. Request mutate: X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret ekle
    5. Downstream servis'e ilet
```

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Gateway Rate Limiting | Servis bazlı rate limiting |
| Swagger auth | Swagger UI'da JWT ile authorize support |

---

## 6. Test Özeti ve Eksik Kısımlar

Test yok.

| Test Türü | Kapsam |
|-----------|--------|
| Unit | JwtService (parse, validate, extract), JwtAuthenticationFilter (auth/non-auth routes) |
| Integration | Full request flow: JWT → header enrichment → downstream routing |

---

## 7. Güncel Sorunlar ve Buglar

Yok.
