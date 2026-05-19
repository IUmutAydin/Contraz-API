package com.founder.debateapp.service.redis.cache;

import lombok.Builder;
import lombok.With;

import java.util.HashMap;
import java.util.Map;

@Builder
@With
public record CachedLiveDebate(
        String id,
        String title,
        String status,
        String format,
        String visibility,
        String tags,
        String creatorId,
        String createdAt
) {
    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put("id", id);
        map.put("title", title);
        map.put("status", status);
        map.put("format", format);
        map.put("visibility", visibility);
        map.put("tags", tags != null ? tags : "");
        map.put("creatorId", creatorId != null ? creatorId : "");
        map.put("createdAt", createdAt);
        return map;
    }

    public static CachedLiveDebate fromMap(Map<String, String> map) {
        return CachedLiveDebate.builder()
                .id(map.getOrDefault("id", ""))
                .title(map.getOrDefault("title", ""))
                .status(map.getOrDefault("status", ""))
                .format(map.getOrDefault("format", ""))
                .visibility(map.getOrDefault("visibility", ""))
                .tags(map.getOrDefault("tags", ""))
                .creatorId(map.getOrDefault("creatorId", ""))
                .createdAt(map.get("createdAt"))
                .build();
    }
}
