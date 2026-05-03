package com.founder.debateapp.service.redis.cache;

import lombok.Builder;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Builder
public record CachedLiveDebate(
        String id,
        String title,
        String topic,
        String status,
        String format,
        String visibility,
        String tags,
        Integer creatorId,
        String creatorFirstName,
        String creatorLastName,
        String creatorUserName,
        String scheduledAt,
        String startedAt,
        Integer durationMinutes,
        String createdAt
) {
    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put("id", id);
        map.put("title", title);
        map.put("topic", topic);
        map.put("status", status);
        map.put("format", format);
        map.put("visibility", visibility);
        map.put("tags", tags);
        map.put("creatorId", String.valueOf(creatorId));
        map.put("creatorFirstName", creatorFirstName);
        map.put("creatorLastName", creatorLastName);
        map.put("creatorUserName", creatorUserName);
        map.put("scheduledAt", scheduledAt);
        map.put("startedAt", startedAt);
        map.put("durationMinutes", durationMinutes != null ? String.valueOf(durationMinutes) : "");
        map.put("createdAt", createdAt);
        return map;
    }

    public static CachedLiveDebate fromMap(Map<String, String> map) {
        return CachedLiveDebate.builder()
                .id(map.getOrDefault("id", ""))
                .title(map.getOrDefault("title", ""))
                .topic(map.getOrDefault("topic", ""))
                .status(map.getOrDefault("status", ""))
                .format(map.getOrDefault("format", ""))
                .visibility(map.getOrDefault("visibility", ""))
                .tags(map.getOrDefault("tags", ""))
                .creatorId(parseInt(map.get("creatorId")))
                .creatorFirstName(map.get("creatorFirstName"))
                .creatorLastName(map.get("creatorLastName"))
                .creatorUserName(map.get("creatorUserName"))
                .scheduledAt(map.get("scheduledAt"))
                .startedAt(map.get("startedAt"))
                .durationMinutes(parseInt(map.get("durationMinutes")))
                .createdAt(map.get("createdAt"))
                .build();
    }

    private static Integer parseInt(String val) {
        if (val == null || val.isBlank()) return null;
        return Integer.parseInt(val);
    }
}
