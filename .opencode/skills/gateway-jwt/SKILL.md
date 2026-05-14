---
name: gateway-jwt
description: API Gateway JWT validation, header enrichment, and route configuration
---

## When to use
When you need to modify API Gateway routes, JWT validation logic, or header enrichment in the gateway.

**Note:** This skill applies to **api-gateway only** (`com.founder.gateway`).

## Architecture

```
Client Request → JwtAuthenticationFilter (WebFilter)
    1. Check path — /auth/** → skip JWT, forward as-is
    2. Extract Bearer token from Authorization header
    3. JwtService.parseToken(jwt) → extract email, userId, authorities
    4. Mutate ServerHttpRequest: add headers
        - X-User-Id: <userId>
        - X-User-Email: <email>
        - X-User-Roles: <comma-separated authorities>
        - X-Gateway-Secret: <shared secret>
    5. Forward to downstream service
```

## Package Structure

```
com.founder.gateway/
├── config/
│   ├── SecurityConfig.java      ← WebFlux security (stateless)
│   └── CorsConfig.java          ← CORS
├── security/
│   └── JwtService.java          ← JWT parse + validate (jjwt 0.12.6)
└── filter/
    └── JwtAuthenticationFilter.java  ← WebFilter: JWT → headers
```

## Routes Configuration

Routes are in config-server (`configs/api-gateway.yml`):

```yaml
spring:
  cloud:
    gateway:
      routes:
        - id: auth-route
          uri: lb://user-service
          predicates:
            - Path=/api/v1/auth/**
          filters:
            - name: JwtAuthenticationFilter
              args:
                skipAuth: true

        - id: user-route
          uri: lb://user-service
          predicates:
            - Path=/api/v1/user/**

        - id: debate-route
          uri: lb://debate-service
          predicates:
            - Path=/api/v1/debates/**

        - id: presence-route
          uri: lb://debate-service
          predicates:
            - Path=/api/v1/presence/**
```

Rules:
- Routes use `lb://service-name` for Eureka-based load balancing
- `/auth/**` routes skip JWT validation
- All other routes require valid JWT

## JwtService (Gateway)

```java
@Service
public class JwtService {

    @Value("${application.security.jwt.secret-key}")
    private String secretKey;

    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(getSignInKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractUsername(String token) {
        return parseToken(token).getSubject();
    }

    private SecretKey getSignInKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secretKey);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
```

## JwtAuthenticationFilter

```java
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter implements WebFilter {

    private final JwtService jwtService;

    @Value("${gateway.secret}")
    private String gatewaySecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var request = exchange.getRequest();
        var path = request.getPath().value();

        // Skip auth for /auth/** paths
        if (path.startsWith("/api/v1/auth")) {
            return chain.filter(exchange);
        }

        var authHeader = request.getHeaders().getFirst("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }

        var token = authHeader.substring(7);
        var claims = jwtService.parseToken(token);

        var mutatedRequest = request.mutate()
                .header("X-User-Id", claims.get("userId", String.class))
                .header("X-User-Email", claims.getSubject())
                .header("X-User-Roles", String.join(",", claims.get("authorities", List.class)))
                .header("X-Gateway-Secret", gatewaySecret)
                .build();

        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }
}
```

## Rules

- Gateway has **no controllers** — filter-based only (WebFlux)
- Gateway has **no DB access** — pure routing + auth
- JWT secret from config-server shared config
- Gateway secret (`gateway.secret`) shared with all downstream services
- Never add business logic to the gateway
- CORS configured in `CorsConfig.java`
