package com.founder.debateservice.controller.presence;

import com.founder.debateservice.dto.response.presence.PresenceUserResponse;
import com.founder.debateservice.service.redis.PresenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/presence")
@RequiredArgsConstructor
@Tag(name = "Presence")
public class PresenceController {

    private final PresenceService presenceService;
    @GetMapping("/online")
    @Operation(summary = "Get online users")

    public ResponseEntity<List<PresenceUserResponse>> getOnlineUsers() {
        return ResponseEntity.ok(presenceService.getOnlineUsers());
    }
}
