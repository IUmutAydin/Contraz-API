---
name: websocket-stomp
description: Implement or modify the STOMP WebSocket flow across api-gateway proxy routes, debate-service, and notification-service. Use for handshake auth, subscription authorization, presence, envelope publishing, or notification queue destination changes.
---

# WebSocket STOMP

## Scope
Three cooperating layers. Verifiable anchors:

- Gateway proxy — `api-gateway/src/main/java/com/founder/gateway/config/RouteConfig.java`
  (`ws-debate-service`, `ws-notification-service` routes; auth via `JwtAuthenticationFilter`,
  see `gateway-jwt` skill)
- debate-service — `src/main/java/com/founder/debateservice/websocket/`:
  `interceptor/{AuthChannelInterceptor,WebSocketHandshakeInterceptor,PresenceChannelInterceptor,DebateSubscriptionAuthorizationInterceptor}.java`,
  `publisher/WsPublisher.java`, `dto/WsEnvelope.java`, `dto/ReactionSnapshot.java`,
  `handler/WebSocketDisconnectHandler.java`, `session/WebSocketSessionRegistry.java`,
  `config/WebSocketConfig.java`
- notification-service — `websocket/interceptor/{AuthChannelInterceptor,WebSocketHandshakeInterceptor,NotificationSubscriptionAuthorizationInterceptor}.java`,
  `websocket/publisher/WsPublisher.java`, `websocket/dto/WsEnvelope.java`

## Proxy + auth flow (rule 26 — downstream has no SecurityContext for frames)

1. Browser targets `/ws/debate` (+ SockJS fallback) or `/ws/notifications`; the gateway
   authenticates the HTTP upgrade with the JWT filter and injects `X-User-Id`,
   `X-User-Roles`, `X-Gateway-Secret` (identical to REST; no separate WS auth exists).
2. **Handshake** — `WebSocketHandshakeInterceptor.beforeHandshake`: verifies
   `X-Gateway-Secret`, parses headers, stores into session attributes:
   `userId` (Integer) + `authorities` (`List<SimpleGrantedAuthority>`).
   Invalid secret or missing user → return `false` (handshake refused), log warn (English).
3. **CONNECT** — `AuthChannelInterceptor` intercepts only `StompCommand.CONNECT`; it
   reads the session attributes and installs the Principal:

```java
var principal = new UserPrincipal(userId, authorities != null ? authorities : List.of());
var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.authorities());
accessor.setUser(auth);
```

   Missing session attributes or missing userId → return `null` (frame rejected).
   After CONNECT every frame carries the trusted Principal (`getName()` = userId).
4. **Disconnect** — `WebSocketDisconnectHandler`: presence offline +, for a bound
   debate session, the moderator-absence depletion timer
   (`debate:deplete:{id}` 300s via `PresenceTimerService`) — no other handler touches
   sessions.

## Subscription rules

| Service | Allowed destinations | Guard |
|---------|----------------------|-------|
| debate-service | only `/topic/debate/{positiveId}` (pattern `^/topic/debate/([1-9]\d*)$` in `DebateSubscriptionAuthorizationInterceptor`) | `DebateDocumentHelper.ensureReadAccess(debateId, userId)` — MongoDB read-access check shared with REST (club/private rules) |
| notification-service | only `/user/queue/notifications` | `NotificationSubscriptionAuthorizationInterceptor` |

- Presence semantics: `PresenceChannelInterceptor` marks ONLINE **only on SUBSCRIBE**
  of a `/topic/debate/{id}` destination (binds `WebSocketSessionRegistry`, calls
  `PresenceService.setOnline`). Plain CONNECT does not make a user online.
- Destination parse failures reject the frame (`null` return), never fall through.

## Envelope publishing

`websocket/dto/WsEnvelope.java` (debate):

```java
public record WsEnvelope<T>(
        String event,
        Integer debateId,
        Instant timestamp,
        T data
) {}
```

`WsPublisher.publishToDebate(debateId, event, data)` sends
`/topic/debate/%d` via `SimpMessagingTemplate`. Payload construction is
`mapper/websocket/WsMapper.java`: lifecycle events → `WsSessionPayload`,
votes → `WsVotePayload`, reactions → `ReactionSnapshot`
(actorUserId + actorEmoji + full emoji count snapshot). **Reaction WS payloads carry no
`userReaction`/`myReaction`** — clients learn own reaction from the REST argument read
(`mongo-read-query` skill).

notification-service publisher:

```java
messagingTemplate.convertAndSendToUser(
        String.valueOf(userId), "/queue/notifications", envelope);
```

(recipient's queue with the same 3-field `WsEnvelope` shape minus debateId).

## Ordering and idempotency contract

- `preservePublishOrder` is **false** in consumer configuration — no global ordering
  guarantee exists across partitions and retries. Two consequences, both mandatory:
  1. **Consumers must be idempotent**: repeated events must not duplicate state; write
     keyed/replacing state (e.g. snapshots replace the previous value, presence
     set-ops are idempotent).
  2. **Conflicts resolve toward newer data**: out-of-order updates keep the latest
     snapshot; clients reconcile final state through REST detail reads.
- Delivery is at-least-once; never design a WS consumer that mutates non-idempotent
  counters or insert-only lists.

## Rules

1. Never trust transport-frame identity for authorization: membership/kick/club checks
   run through the services (the subscription guard does the debate read-access check).
2. New event type → mapping row in `WsMapper` + explicit event constant; keep the
   envelope generic (`WsEnvelope<T>`), payload DTOs per event in `dto/`.
3. Do not add direct push calls in controllers/services — publication happens through
   consumers (`debate-websocket-sync`) or WsPublisher-backed flows only.
4. Interceptor changes get unit tests (`unit/websocket/*Test` in both services); ITs use
   the `test-pattern` skill (`KafkaBaseIT` async assertions).

## Anchor index (exact paths)

| Item | Path |
|------|------|
| Gateway WS proxy | `api-gateway/src/main/java/com/founder/gateway/config/RouteConfig.java` (`ws-debate-service` prefixPath + `ws-notification-service` rewrite) |
| Gateway JWT for WS | `api-gateway/src/main/java/com/founder/gateway/filter/JwtAuthenticationFilter.java` |
| debate handshake | `debate-service/src/main/java/com/founder/debateservice/websocket/interceptor/WebSocketHandshakeInterceptor.java` |
| debate CONNECT | `debate-service/src/main/java/com/founder/debateservice/websocket/interceptor/AuthChannelInterceptor.java` |
| Subscription guard | `debate-service/src/main/java/com/founder/debateservice/websocket/interceptor/DebateSubscriptionAuthorizationInterceptor.java` |
| Presence | `debate-service/src/main/java/com/founder/debateservice/websocket/interceptor/PresenceChannelInterceptor.java`; `service/redis/PresenceService.java`; `websocket/session/WebSocketSessionRegistry.java` |
| Disconnect | `debate-service/src/main/java/com/founder/debateservice/websocket/handler/WebSocketDisconnectHandler.java` + `listener/DebateDepletionListener.java` |
| Publisher + envelope | `debate-service/src/main/java/com/founder/debateservice/websocket/publisher/WsPublisher.java`, `websocket/dto/WsEnvelope.java`, `WsSessionPayload.java`, `WsVotePayload.java`, `ReactionSnapshot.java` |
| Payload mapper | `debate-service/src/main/java/com/founder/debateservice/mapper/websocket/WsMapper.java` |
| notification publisher | `notification-service/src/main/java/com/founder/notificationservice/websocket/publisher/WsPublisher.java` (`/queue/notifications` via `convertAndSendToUser`) |
| notification auth | `notification-service/src/main/java/com/founder/notificationservice/websocket/interceptor/{AuthChannelInterceptor,WebSocketHandshakeInterceptor,NotificationSubscriptionAuthorizationInterceptor}.java` |
| WS config | `debate-service/.../config/WebSocketConfig.java` (interceptor registration + endpoint prefix study before changes) |
| Consumer feeders | `debate-service/.../kafka/consumer/debate/DebateWebSocketConsumer.java`; `notification-service/.../kafka/consumer/notification/NotificationWebSocketConsumer.java` |
| Interceptor tests | `debate-service/src/test/java/com/founder/debateservice/unit/websocket/`, `notification-service/src/test/.../unit/websocket/` |

## Common failure modes (reject in review)

- Trusting a transport-frame Principal for mutations without the service-level access
  check (subscription guard does the debate read-access check; REST identity rules apply
  to sends).
- Hand-rolling extra STOMP destinations — the allowlists are exactly
  `/topic/debate/{positiveId}` (debate) and the user queue `/user/queue/notifications`
  (notification).
- Assuming CONNECT implies presence — online state starts only with the allowed
  `/topic/debate/{id}` SUBSCRIBE (`PresenceChannelInterceptor`).
- Treating WS delivery as ordered/reliable — `preservePublishOrder=false` means the
  consumers must be idempotent; late/duplicate snapshots must not corrupt state.
- Publishing per-event envelope types at the root — keep `WsEnvelope<T>` generic with
  payload DTOs in `websocket/dto/` and add/extend `WsMapper` mappings in pairs.
- Adding direct `SimpMessagingTemplate` use in services/controllers outside
  `WsPublisher` — the wrapper centralizes destination constants.
