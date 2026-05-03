package com.founder.debateapp.controller.presence;

import com.founder.debateapp.dto.request.presence.HeartbeatRequest;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.redis.PresenceService;
import com.founder.debateapp.service.redis.UserProfileCacheService;
import com.founder.debateapp.service.redis.cache.CachedUserProfile;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@RestController
@RequestMapping("/presence")
@RequiredArgsConstructor
@Tag(name = "Presence")
public class PresenceController {

    private final PresenceService presenceService;
    private final UserProfileCacheService userProfileCacheService;

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> heartbeat(
            @AuthenticationPrincipal User currentUser,
            @RequestBody(required = false) HeartbeatRequest request) {
        Integer debateId = request != null ? request.debateId() : null;
        presenceService.heartbeat(currentUser.getId(), debateId);

        String avatarUrl = currentUser.getProfile() != null
                ? currentUser.getProfile().getProfilePictureUrl() : null;
        userProfileCacheService.cacheProfile(CachedUserProfile.builder()
                .userId(currentUser.getId())
                .username(currentUser.getUserNameField())
                .firstName(currentUser.getFirstName())
                .lastName(currentUser.getLastName())
                .avatarUrl(avatarUrl)
                .build());

        return ResponseEntity.ok().build();
    }

    @GetMapping("/online")
    public ResponseEntity<Set<Object>> getOnlineUsers() {
        return ResponseEntity.ok(presenceService.getOnlineUserIds());
    }
}
