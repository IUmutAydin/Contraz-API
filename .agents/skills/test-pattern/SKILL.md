---
name: test-pattern
description: Add or update Contraz-API unit, integration, Kafka, MongoDB, Redis, security, mapper, and controller tests. Use whenever production behavior changes, a regression is fixed, or test coverage is requested.
---

# Test Pattern

1. Read the root and target service `AGENTS.md`, production code under test, neighboring tests, shared test configuration, fixtures, and application-test configuration.
2. Modify only `src/test` when acting as the `test-writer` agent. Report production defects instead of editing `src/main`.
3. Follow current test structure rather than generic templates.
4. Use JUnit 5, Mockito, AssertJ, existing builders, and English `method_scenario_expectedBehavior` names for unit tests.
5. Keep unit tests free of Spring context and mock all collaborators.
6. Use existing singleton Testcontainers and base integration classes. Do not introduce another container lifecycle pattern.
7. Exercise downstream authentication with `X-Gateway-Secret` and `X-User-*` headers; do not mint JWTs outside api-gateway tests.
8. Use Awaitility for asynchronous Kafka and eventual-consistency assertions. Do not use `Thread.sleep`.
9. Verify observable side effects in PostgreSQL, MongoDB, Redis, Kafka, S3, or HTTP responses as appropriate.
10. Cover success, validation, authorization, not-found, conflict, idempotency, and downstream failure paths proportional to risk.
11. Run commands only through `scripts/dev.sh`:
    - `scripts/dev.sh test-unit <service>`
    - `scripts/dev.sh test-it <service>`
    - `scripts/dev.sh test-pattern "<pattern>" --service <service>`
    - `scripts/dev.sh test-compile <service>`
    - `scripts/dev.sh test <service>`
12. Do not invoke Maven or service wrappers directly.
