package com.founder.debateapp.controller.presence;

import com.founder.debateapp.dto.request.presence.HeartbeatRequest;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.redis.PresenceService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/presence")
@RequiredArgsConstructor
@Tag(name = "Presence")
public class PresenceController {

    private final PresenceService presenceService;

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> heartbeat(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody(required = false) HeartbeatRequest request) {
        Integer debateId = request != null ? request.debateId() : null;
        presenceService.heartbeat(currentUser.id(), debateId);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/online")
    public ResponseEntity<List<Integer>> getOnlineUsers() {
        return ResponseEntity.ok(presenceService.getOnlineUserIds());
    }
}
