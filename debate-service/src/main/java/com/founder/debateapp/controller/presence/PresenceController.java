package com.founder.debateapp.controller.presence;

import com.founder.debateapp.service.redis.PresenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
    @Operation(summary = "Get online users", description = "Returns the list of currently online user IDs")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "List of online user IDs"))
    public ResponseEntity<List<Integer>> getOnlineUsers() {
        return ResponseEntity.ok(presenceService.getOnlineUserIds());
    }
}
