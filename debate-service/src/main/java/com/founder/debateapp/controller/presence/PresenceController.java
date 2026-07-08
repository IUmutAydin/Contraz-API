package com.founder.debateapp.controller.presence;

import com.founder.debateapp.dto.response.presence.PresenceUserResponse;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.service.redis.PresenceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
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
    @Operation(summary = "Get online users", description = "Returns enriched list of currently online users with profile and debate info")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "List of online users with enriched data"
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    public ResponseEntity<List<PresenceUserResponse>> getOnlineUsers() {
        return ResponseEntity.ok(presenceService.getOnlineUsers());
    }
}
