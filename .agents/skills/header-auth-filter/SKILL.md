---
name: header-auth-filter
description: Implement or modify downstream gateway-secret authentication, UserPrincipal creation, SecurityContext setup, and STOMP authentication. Use in user-service, debate-service, or file-service; not for gateway JWT parsing.
---

# Header Auth Filter

1. Read the root and target service `AGENTS.md` plus its current security classes and controller tests.
2. Validate `X-Gateway-Secret` before trusting any `X-User-*` header.
3. Build the existing `UserPrincipal` shape from user ID, email, and roles, then set the `SecurityContext` for the request.
4. Reject malformed IDs, missing required headers, invalid secrets, and invalid roles consistently with existing behavior.
5. Do not parse or validate JWTs in downstream services.
6. Preserve public Swagger and explicitly public endpoint rules from the target service.
7. For STOMP/WebSocket traffic, use `AuthChannelInterceptor` and session attributes to populate `SecurityContext`; do not assume an HTTP downstream context survives.
8. Read the gateway secret from Config Server-backed properties and never log it.
9. Define tests for successful authentication, each rejection path, public paths, role mapping, and STOMP setup. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Run through `scripts/dev.sh`.
