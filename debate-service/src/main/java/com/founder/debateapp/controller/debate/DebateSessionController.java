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
                                    name = "INVALID_DEBATE_STATUS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":411,\"businessErrorDescription\":\"Invalid debate status for this operation\",\"error\":\"Debate can only be started from DRAFT or SCHEDULED status\"}"
                            )
                    )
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
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INVALID_DEBATE_STATUS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":411,\"businessErrorDescription\":\"Invalid debate status for this operation\",\"error\":\"Debate can only be ended from LIVE status\"}"
                            )
                    )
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
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INVALID_DEBATE_STATUS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":411,\"businessErrorDescription\":\"Invalid debate status for this operation\",\"error\":\"Debate cannot be cancelled from COMPLETED or CANCELLED status\"}"
                            )
                    )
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
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.cancel(id, currentUser.id());
        return ResponseEntity.ok().build();
    }
}
