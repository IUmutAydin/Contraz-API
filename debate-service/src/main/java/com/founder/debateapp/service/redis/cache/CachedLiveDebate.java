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
        Creator creator,
        String scheduledAt,
        String startedAt,
        Integer durationMinutes,
        String createdAt
) {
    @Builder
    public record Creator(
            Integer userId,
            String firstName,
            String lastName,
            String userName
    ) {}

    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put("id", id);
        map.put("title", title);
        map.put("status", status);
        map.put("format", format);
        map.put("visibility", visibility);
        map.put("tags", tags);
        map.put("creatorId", String.valueOf(creator.userId()));
        map.put("creatorFirstName", creator.firstName());
        map.put("creatorLastName", creator.lastName());
        map.put("creatorUserName", creator.userName());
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
                .status(map.getOrDefault("status", ""))
                .format(map.getOrDefault("format", ""))
                .visibility(map.getOrDefault("visibility", ""))
                .tags(map.getOrDefault("tags", ""))
                .creator(Creator.builder()
                        .userId(parseInt(map.get("creatorId")))
                        .firstName(map.get("creatorFirstName"))
                        .lastName(map.get("creatorLastName"))
                        .userName(map.get("creatorUserName"))
                        .build())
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
