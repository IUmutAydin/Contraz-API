---
name: gateway-jwt
description: Implement or review JWT parsing, validation, public-path handling, header enrichment, routing, and WebSocket proxy authentication in api-gateway. Use only for gateway-side JWT concerns.
---

# Gateway JWT

1. Read the root and `api-gateway/AGENTS.md`, current WebFlux filters, `JwtService`, routes, security configuration, rate limiter, and Config Server properties.
2. Keep JWT validation exclusively in api-gateway.
3. Preserve the reactive WebFlux chain. Do not introduce servlet APIs or blocking calls.
4. On authenticated traffic, overwrite trusted downstream headers with gateway-derived `X-User-Id`, `X-User-Email`, `X-User-Roles`, and `X-Gateway-Secret` values.
5. Keep public auth and documentation paths aligned with existing route matching. Verify `/ws/**` behavior separately.
6. Read JWT and gateway secrets from configuration. Never hardcode or log them.
7. Preserve filter ordering relative to rate limiting and routing.
8. Define tests for valid, missing, malformed, expired, and unauthorized tokens plus public and WebSocket routes. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run them through `scripts/dev.sh`.
