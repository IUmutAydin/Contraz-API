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

---

## 3. Teknolojiler

| Teknoloji | Versiyon | Kullanım |
|-----------|----------|----------|
| Spring Cloud Gateway | WebFlux | Reactive gateway |
| jjwt | 0.12.6 | JWT parse + validate |
| Eureka Client | — | Service discovery (lb://) |

---

## 4. Servis İçeriği Hakkında Özet

API Gateway; JWT validation, header enrichment ve routing yapar. WebFlux tabanlı (reactive), stateless session. `JwtAuthenticationFilter` her request'i yakalar: `/auth/**` → skip, diğerleri → JWT validate → header ekle → downstream'a ilet. Routing Eureka-based load balancing ile.

### Routes

| Route | Target | Auth |
|-------|--------|------|
| `/api/v1/auth/**` | `lb://user-service` | Public |
| `/api/v1/user/**` | `lb://user-service` | JWT required |
| `/api/v1/debates/**` | `lb://debate-service` | JWT required |
| `/api/v1/presence/**` | `lb://debate-service` | JWT required |

### Authentication Flow

```
Request → JwtAuthenticationFilter:
    1. Authorization: Bearer <token> kontrolü
    2. /auth/** → JWT skip, direkt ilet
    3. JwtService.parseToken() → email, userId, authorities çıkar
    4. Request mutate: X-User-Id, X-User-Email, X-User-Roles, X-Gateway-Secret ekle
    5. Downstream servis'e ilet
```

---

## 5. Uygulanması Planlanan Kısımlar

| Özellik | Açıklama |
|---------|----------|
| Gateway Rate Limiting | Servis bazlı rate limiting |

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
