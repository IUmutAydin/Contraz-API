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
        String profilePictureId
) {
    public Map<String, String> toMap() {
        Map<String, String> map = new HashMap<>();
        map.put("userId", userId.toString());
        map.put("username", username != null ? username : "");
        map.put("firstName", firstName != null ? firstName : "");
        map.put("lastName", lastName != null ? lastName : "");
        map.put("profilePictureId", profilePictureId != null ? profilePictureId : "");
        return map;
    }

    public static CachedUserProfile fromMap(Map<String, String> map) {
        return CachedUserProfile.builder()
                .userId(Integer.valueOf(map.getOrDefault("userId", "0")))
                .username(map.getOrDefault("username", ""))
                .firstName(map.getOrDefault("firstName", ""))
                .lastName(map.getOrDefault("lastName", ""))
                .profilePictureId(map.getOrDefault("profilePictureId", ""))
                .build();
    }
}
