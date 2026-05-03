package com.founder.debateapp.service.redis.cache;

import lombok.Builder;

import java.util.HashMap;
import java.util.Map;

@Builder
public record CachedParticipant(
        String side,
        String role,
        String status
) {
    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put("side", side != null ? side : "");
        map.put("role", role != null ? role : "");
        map.put("status", status != null ? status : "");
        return map;
    }

    public static CachedParticipant fromMap(Map<String, String> map) {
        return CachedParticipant.builder()
                .side(map.get("side"))
                .role(map.get("role"))
                .status(map.get("status"))
                .build();
    }
}
