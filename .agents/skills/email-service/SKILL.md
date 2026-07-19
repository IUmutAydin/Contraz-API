---
name: email-service
description: Implement or modify user-service verification, notification, token, and Thymeleaf email flows. Use for mail templates, activation or reset tokens, confirmation endpoints, and email delivery behavior.
---

# Email Service

1. Read `AGENTS.md`, `user-service/AGENTS.md`, the existing mail service, token entity and repository, templates, configuration, and tests.
2. Keep email ownership in user-service. Do not introduce a synchronous call from another service.
3. Reuse the current token lifecycle, hashing or encoding, expiry, single-use, and invalidation behavior.
4. Keep templates under the established resource path and pass explicit model values.
5. Keep subjects, template text, and logs consistent with the existing English-language conventions.
6. Do not log tokens, credentials, reset links, or personal data beyond current safe practice.
7. Keep persistence changes transactional with `org.springframework.transaction.annotation.Transactional`.
8. Read mail properties from Config Server-backed configuration. Do not hardcode secrets or environment-specific URLs.
9. Define unit-test scenarios for success, expiry, invalid, reused, and delivery-failure paths. Only `test-writer` may modify `src/test`; other roles hand the scenarios to the root agent. Use existing test doubles and run through `scripts/dev.sh`.
