package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.ReactionService;
import com.founder.debateapp.service.query.DebateQueryService;
import com.founder.debateapp.service.redis.ReactionCacheService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Action")
public class DebateActionController {

    private final ArgumentService argumentService;
    private final DebateQueryService debateQueryService;
    private final ReactionService reactionService;
    private final ReactionCacheService reactionCacheService;

    @Operation(summary = "Get arguments for a debate", description = "Returns arguments for a debate using cursor-based pagination.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Arguments returned"),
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
    @GetMapping("/{id}/arguments")
    public ResponseEntity<ArgumentPageResponse> arguments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Cursor for pagination (argument UUID)", example = "550e8400-e29b-41d4-a716-446655440000") @RequestParam(required = false) String cursor,
            @Parameter(description = "Pagination direction: FORWARD or BACKWARD") @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @Parameter(description = "Number of arguments to return") @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(debateQueryService.arguments(id, currentUser.id(), cursor, direction, limit));
    }

    @Operation(summary = "Create an argument", description = "Creates a new argument in a debate. The user must be an accepted participant.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Argument created successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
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
                    description = "Access denied, not a participant, or observers cannot perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_ACCESS_FORBIDDEN",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"DEBATE_ACCESS_FORBIDDEN\",\"businessErrorCode\":402,\"message\":\"You do not have access to this debate\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "PARTICIPATION_REQUIRED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"PARTICIPATION_REQUIRED\",\"businessErrorCode\":410,\"message\":\"You are not a participant of this debate\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "OBSERVER_ACTION_FORBIDDEN",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"OBSERVER_ACTION_FORBIDDEN\",\"businessErrorCode\":415,\"message\":\"Observers cannot perform this action\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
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
    @PostMapping("/{id}/argument")
    public ResponseEntity<ArgumentResponse> addArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid ArgumentCreateRequest request) {
        return ResponseEntity.ok(argumentService.addArgument(id, currentUser.id(), request));
    }

    @Operation(summary = "Edit an argument", description = "Edits an existing argument. Only the argument author can edit.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Argument updated successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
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
                    description = "You can only modify your own content",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "CONTENT_OWNER_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CONTENT_OWNER_REQUIRED\",\"businessErrorCode\":430,\"message\":\"You can only modify your own content\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate or argument not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "ARGUMENT_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"ARGUMENT_NOT_FOUND\",\"businessErrorCode\":431,\"message\":\"Argument not found\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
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
    @PutMapping("/{id}/argument/{argId}")
    public ResponseEntity<ArgumentResponse> updateArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId,
            @RequestBody @Valid ArgumentUpdateRequest request) {
        return ResponseEntity.ok(argumentService.updateArgument(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Delete an argument", description = "Deletes an argument. Only the argument author can delete it.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Argument deleted successfully"),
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
                    description = "You can only modify your own content",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "CONTENT_OWNER_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CONTENT_OWNER_REQUIRED\",\"businessErrorCode\":430,\"message\":\"You can only modify your own content\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate or argument not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "ARGUMENT_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"ARGUMENT_NOT_FOUND\",\"businessErrorCode\":431,\"message\":\"Argument not found\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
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
    @DeleteMapping("/{id}/argument/{argId}")
    public ResponseEntity<Void> deleteArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId) {
        argumentService.deleteArgument(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get reactions for an argument", description = "Returns reactions for the supplied argument UUID after validating debate read access. Argument existence is not validated separately.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reactions returned"),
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
                    description = "Authenticated user cannot read this debate",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_ACCESS_FORBIDDEN",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"DEBATE_ACCESS_FORBIDDEN\",\"businessErrorCode\":402,\"message\":\"You do not have access to this debate\",\"path\":\"/api/v1/resource\"}"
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
    @GetMapping("/{id}/argument/{argId}/reactions")
    public ResponseEntity<List<ReactionResponse>> reactions(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId) {
        return ResponseEntity.ok(reactionService.getReactionsByArgument(id, argId, currentUser.id()));
    }

    @Operation(summary = "Add a reaction to an argument", description = "Adds a reaction directly to Redis with scheduled MongoDB flush. This write does not validate debate, argument, or participant existence.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reaction added successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body or duplicate reaction",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
                                    ),
                                    @ExampleObject(
                                            name = "REACTION_ALREADY_EXISTS",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"REACTION_ALREADY_EXISTS\",\"businessErrorCode\":433,\"message\":\"You have already reacted to this argument\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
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
    @PostMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> addReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionCacheService.addReaction(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Change reaction on an argument", description = "Updates the current user's Redis reaction with scheduled MongoDB flush. This write does not validate debate, argument, or participant existence.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reaction updated successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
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
                    responseCode = "404",
                    description = "The current user has no reaction for the supplied argument UUID",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "REACTION_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"REACTION_NOT_FOUND\",\"businessErrorCode\":434,\"message\":\"Reaction not found\",\"path\":\"/api/v1/resource\"}"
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
    @PutMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> updateReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionCacheService.updateReaction(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Remove reaction from an argument", description = "Removes the current user's Redis reaction with scheduled MongoDB flush. This write does not validate debate, argument, or participant existence.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Reaction removed successfully"),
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
                    responseCode = "404",
                    description = "The current user has no reaction for the supplied argument UUID",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "REACTION_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"REACTION_NOT_FOUND\",\"businessErrorCode\":434,\"message\":\"Reaction not found\",\"path\":\"/api/v1/resource\"}"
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
    @DeleteMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<Void> deleteReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId) {
        reactionCacheService.deleteReaction(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
