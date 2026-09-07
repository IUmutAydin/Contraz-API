package com.founder.debateapp.controller.debate;

import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.debate.DebateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Session")
public class DebateSessionController {

    private final DebateService debateService;

    @Operation(summary = "Start a debate session", description = "Transitions a DRAFT or SCHEDULED debate to LIVE. The creator or a moderator can start the session.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate session started successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid debate status for this operation",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_STATE_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"DEBATE_STATE_INVALID\",\"businessErrorCode\":403,\"message\":\"Invalid debate state for this operation\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "MANAGEMENT_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PostMapping("/{id}/start")
    public ResponseEntity<Void> start(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.start(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "End a debate session", description = "Transitions a LIVE debate to COMPLETED. Only the creator or a moderator can end the session.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate session ended successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid debate status for this operation",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_STATE_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"DEBATE_STATE_INVALID\",\"businessErrorCode\":403,\"message\":\"Invalid debate state for this operation\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "MANAGEMENT_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PostMapping("/{id}/end")
    public ResponseEntity<Void> end(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.end(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Cancel a debate", description = "Cancels a debate unless it is already COMPLETED or CANCELLED. The creator or a moderator can cancel.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate cancelled successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid debate status for this operation",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_STATE_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"DEBATE_STATE_INVALID\",\"businessErrorCode\":403,\"message\":\"Invalid debate state for this operation\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "MANAGEMENT_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.cancel(id, currentUser.id());
        return ResponseEntity.ok().build();
    }
}
