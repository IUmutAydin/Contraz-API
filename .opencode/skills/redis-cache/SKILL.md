---
name: redis-cache
description: Redis cache management for debate-service — manual cache, no @Cacheable, never source of truth
---

## When to use
When you need to add, modify, or interact with Redis cache in debate-service. This includes cache DTOs, cache services, and TTL management.

**Note:** Redis is used in **debate-service only**. user-service has no Redis dependency.

## Architecture

```
Service → RedisTemplate<String, Object> → Redis 7
         (JSON serializer for values, String for keys)
```

## Key Structure

| Key Pattern | Type | Content | TTL |
|-------------|------|---------|-----|
| `debate:live:{id}` | Hash | 16 fields (title, topic, status...) | 2h |
| `debate:live:ids` | Set | LIVE debate ID strings | 2h |
| `debate:votes:{id}` | Hash | FOR count, AGAINST count | 2h |
| `debate:participant:{id}:{userId}` | Hash | side, role, status | 2h |
| `debate:participants:{id}` | Set | ACCEPTED userId strings only | 2h |
| `user:profile:{userId}` | Hash | userId, username, firstName, lastName, avatarUrl | 2h |
| `presence:user:{userId}` | Hash | status, lastSeen, currentDebate | 60s |
| `presence:online` | Set | Online userId strings | 60s |

## Cache DTO Template

Cache DTOs use `@Builder` and provide `toMap()` / `fromMap()` for Redis hash conversion:

```java
package com.founder.debateservice.service.redis.cache;

import lombok.*;
import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CachedUserProfile {

    private Integer userId;
    private String username;
    private String firstName;
    private String lastName;
    private String avatarUrl;

    public Map<String, String> toMap() {
        return Map.of(
            "userId", String.valueOf(userId),
            "username", username != null ? username : "",
            "firstName", firstName != null ? firstName : "",
            "lastName", lastName != null ? lastName : "",
            "avatarUrl", avatarUrl != null ? avatarUrl : ""
        );
    }

    public static CachedUserProfile fromMap(Map<String, String> map) {
        return CachedUserProfile.builder()
                .userId(Integer.parseInt(map.get("userId")))
                .username(map.get("username"))
                .firstName(map.get("firstName"))
                .lastName(map.get("lastName"))
                .avatarUrl(map.get("avatarUrl"))
                .build();
    }
}
```

## Cache Service Template

```java
@Service
@RequiredArgsConstructor
@Slf4j
public class UserProfileCacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String KEY_PREFIX = "user:profile:";
    private static final long TTL_HOURS = 2;

    public void cacheProfile(CachedUserProfile profile) {
        var key = KEY_PREFIX + profile.getUserId();
        redisTemplate.opsForHash().putAll(key, profile.toMap());
        redisTemplate.expire(key, Duration.ofHours(TTL_HOURS));
    }

    public CachedUserProfile getCachedProfile(Integer userId) {
        var key = KEY_PREFIX + userId;
        var map = redisTemplate.<String, String>opsForHash().entries(key);
        if (map.isEmpty()) return null;
        return CachedUserProfile.fromMap(map);
    }

    public void invalidateCache(Integer userId) {
        redisTemplate.delete(KEY_PREFIX + userId);
    }
}
```

## Rules

- **RedisTemplate** with JSON serializer for values, String for keys
- **No `@Cacheable`** — manual cache management via service classes
- **Redis is NEVER source of truth** — always a cache of PG or MongoDB data
- **TTL:** Cache 2h, Presence 60s
- **Cache DTO:** Java record or class with `@Builder`, `toMap()`/`fromMap()` for hash conversion
- **Key naming:** `{domain}:{entity}:{id}` or `{domain}:{entity}:{id}:{subId}`
- **Never store sensitive data** in Redis
- **Cache population:** Via Kafka consumer (user profiles) or Outbox listeners (debate data)
