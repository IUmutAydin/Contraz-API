---
name: header-auth-filter
description: Implement or modify downstream gateway-secret authentication, UserPrincipal creation, SecurityContext setup, and STOMP authentication. Use in user-service, debate-service, file-service, or notification-service; not for gateway JWT parsing.
---

# Header Auth Filter

## Scope
Downstream services: **user-service, debate-service, file-service,
notification-service**. Each owns a copy of `security/HeaderAuthFilter.java` +
`security/UserPrincipal.java` (+ `SecurityConfig.java`). Real anchors:

- `debate-service/src/main/java/com/founder/debateservice/security/HeaderAuthFilter.java`
- `notification-service/src/main/java/com/founder/notificationservice/security/HeaderAuthFilter.java`
- `debate-service/src/main/java/com/founder/debateservice/security/UserPrincipal.java`
- `debate-service/src/main/java/com/founder/debateservice/security/SecurityConfig.java`
- WebSocket variants: `debate-service/.../websocket/interceptor/WebSocketHandshakeInterceptor.java`,
  `websocket/interceptor/AuthChannelInterceptor.java`
  (notification-service mirror under `notification-service/.../websocket/interceptor/`)

## Contract (rule 12 — no JWT parsing downstream)

Gateway forwards exactly three headers: `X-Gateway-Secret`, `X-User-Id` (positive
Integer from JWT sub), `X-User-Roles` (comma list). **No email identity is forwarded** —
the gateway strips client-supplied email-type headers and downstream `UserPrincipal` has
no email field (record of id + authorities only); never read an email-style user header.

## Full filter skeleton (debate-service copy)

```java
@Override
protected void doFilterInternal(HttpServletRequest request,
                                HttpServletResponse response,
                                FilterChain filterChain) throws ServletException, IOException {
    var secret = request.getHeader("X-Gateway-Secret");
    if (secret == null || !secret.equals(gatewaySecret)) {
        filterChain.doFilter(request, response);
        return;
    }
    var userId = parseInteger(request.getHeader("X-User-Id"));
    var roles = request.getHeader("X-User-Roles");
    if (userId == null) {
        filterChain.doFilter(request, response);
        return;
    }
    var authorities = parseRoles(roles);
    var principal = UserPrincipal.of(userId, authorities);
    var authentication = new UsernamePasswordAuthenticationToken(principal, null, authorities);
    SecurityContextHolder.getContext().setAuthentication(authentication);
    filterChain.doFilter(request, response);
}
```

## Semantics (all copies)

1. Verify `X-Gateway-Secret` against `${gateway.secret}`.
2. **Pass-through on failure**: no/invalid secret or no/workable `X-User-Id` simply
   continues the chain — the filter never writes 401/403 itself. Rejection comes from
   `security/SecurityConfig.java`:
   - `AuthenticationEntryPoint` → `ErrorResponseWriter.write(request, response, AUTHENTICATION_REQUIRED)`
   - `AccessDeniedHandler` → `ACCESS_DENIED`
3. `parseRoles` normalizes each comma token to the `ROLE_` prefix
   (`ADMIN` → `ROLE_ADMIN`); blank header → empty authority list.
4. `parseInteger` rejects non-positive and non-numeric user ids → pass-through.
5. Registered `addFilterBefore(headerAuthFilter, UsernamePasswordAuthenticationFilter.class)`;
   `sessionManagement(STATELESS)`; `@EnableMethodSecurity(securedEnabled = true)` for
   `@PreAuthorize` use.
6. Public permitAll list sits in `SecurityConfig` (api-docs, swagger, `/ws/**`,
   `/ws/info/**`, actuator…) — per-service duplicates (file-service exposes swagger,
   notification adds nothing else).

## UserPrincipal (exact record shape)

```java
public record UserPrincipal(
        Integer id,
        Collection<? extends GrantedAuthority> authorities
) implements Principal {
    public static UserPrincipal of(Integer id, Collection<? extends GrantedAuthority> authorities) { ... }
    @Override public String getName() { return String.valueOf(id); }
}
```

No email, no username. Controllers bind via
`@AuthenticationPrincipal UserPrincipal currentUser` and use `currentUser.id()`;
`getName()` doubles as the STOMP Principal name (`websocket-stomp` skill).

## STOMP flow (same pattern in debate + notification services)

1. Handshake — `WebSocketHandshakeInterceptor`: secret check → parse headers → store
   `userId` (Integer) + `authorities` (`List<SimpleGrantedAuthority>`) into session
   attributes → hand back otherwise.
2. CONNECT — `AuthChannelInterceptor` reads session attributes, sets
   `accessor.setUser(UsernamePasswordAuthenticationToken(UserPrincipal(...)))`; rejects
   the frame (`null` return) when attributes/user id are missing.
3. After CONNECT, subscription authorization and presence interceptors run their checks
   with the trusted Principal (debate: `/topic/debate/{positiveId}` read-access check).

## Rules

1. Bootstraping a new service = copy the closest existing triple
   (filter + principal + SecurityConfig) — don't redesign the contract; the four copies
   must stay behaviorally identical (secret check, `ROLE_` normalization, pass-through).
2. Never add an `X-User-*` header; missing data travels in Kafka event payloads (rule 23,
   rule 27).
3. Never write HTTP status codes from the filter — let the security exception handlers
   and `BusinessErrorCodes.AUTHENTICATION_REQUIRED/ACCESS_DENIED` produce canonical
   bodies (see `exception-handler` skill).
4. Tests: `MockMvc` request setters with gateway headers
   (`X-Gateway-Secret` + `X-User-Id` + `X-User-Roles`), unauthorized plain requests
   assert 495/401 bodies. Test idioms live in the `test-pattern` skill.

## Anchor index (exact paths)

| Item | Path |
|------|------|
| debate filter triple | `debate-service/src/main/java/com/founder/debateservice/security/HeaderAuthFilter.java`, `UserPrincipal.java`, `SecurityConfig.java` |
| user filter triple | `user-service/src/main/java/com/founder/userservice/security/HeaderAuthFilter.java`, `UserPrincipal.java`, `SecurityConfig.java` (+ `JwtService.java` — generation only, `/auth/**` flows) |
| file filter triple | `file-service/src/main/java/com/founder/fileservice/security/HeaderAuthFilter.java`, `UserPrincipal.java`, `SecurityConfig.java` |
| notification filter triple | `notification-service/src/main/java/com/founder/notificationservice/security/HeaderAuthFilter.java`, `UserPrincipal.java`, `SecurityConfig.java` |
| debate WS auth | `debate-service/src/main/java/com/founder/debateservice/websocket/interceptor/WebSocketHandshakeInterceptor.java`, `AuthChannelInterceptor.java`, `DebateSubscriptionAuthorizationInterceptor.java`, `PresenceChannelInterceptor.java` |
| notification WS auth | `notification-service/src/main/java/com/founder/notificationservice/websocket/interceptor/WebSocketHandshakeInterceptor.java`, `AuthChannelInterceptor.java`, `NotificationSubscriptionAuthorizationInterceptor.java` |
| Error writers (used by SecurityConfig) | `<service>/.../exception/handler/ErrorResponseWriter.java` (servlet) and `exception/handler/ExceptionResponse.java` + `ErrorResponseFactory.java` |
| Gateway counterpart | `api-gateway/src/main/java/com/founder/gateway/filter/JwtAuthenticationFilter.java` (source of the forwarded headers) |

Per-service permitAll nuances to copy rather than invent: debate allows
`/ws/**` + `/ws/info/**` (handshake is guarded by the interceptor), file-service
exposes swagger, notification keeps actuator only (check each `SecurityConfig` before
changing).

## Common failure modes (reject in review)

- Writing a 401/403 from the filter itself — fail-open pass-through + SecurityConfig
  entry point is the contract; the filter only enforces context on valid headers.
- Fail-closing on missing secret (rejecting the request inside the filter) — anonymous
  endpoints (public paths) must continue to work when the gateway secret is absent.
- Reading email-style user headers anywhere downstream — the record shape
  (`Integer id`, authorities) is the only identity.
- `parseRoles` variants that skip the `ROLE_` prefix or accept spaces — the split +
  trim + prefix logic is shared across all four copies.
- Fixing a security bug in only one service's copy — the four copies are behaviorally
  one contract; grep all of them.
- Storing `Set`-semantics authorities (unordered) into the principal — downstream
  checks rely on the list order only for logging; keep `List` semantics.
- Installing a JWT parser (`JwtService`-like) in any downstream service — JWT validation
  belongs exclusively to api-gateway.
