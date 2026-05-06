package com.founder.debateapp.service.redis.cache;

import lombok.Builder;
import lombok.With;

import java.util.HashMap;
import java.util.Map;

@Builder
@With
public record CachedUserProfile(
        Integer userId,
        String username,
        String firstName,
        String lastName,
        String avatarUrl
) {
    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put("userId", userId.toString());
        map.put("username", username != null ? username : "");
        map.put("firstName", firstName != null ? firstName : "");
        map.put("lastName", lastName != null ? lastName : "");
        map.put("avatarUrl", avatarUrl != null ? avatarUrl : "");
        return map;
    }

    public static CachedUserProfile fromMap(Map<String, String> map) {
        return CachedUserProfile.builder()
                .userId(Integer.valueOf(map.getOrDefault("userId", "0")))
                .username(map.get("username"))
                .firstName(map.get("firstName"))
                .lastName(map.get("lastName"))
                .avatarUrl(map.get("avatarUrl"))
                .build();
    }
}
