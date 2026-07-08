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
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
    @GetMapping("/{id}/arguments")
    public ResponseEntity<ArgumentPageResponse> arguments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Cursor for pagination (argument ID)") @RequestParam(required = false) String cursor,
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"content must not be blank\"]}"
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
                    description = "Access denied, not a participant, or observers cannot perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_ACCESS_DENIED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":402,\"businessErrorDescription\":\"You do not have access to this debate\",\"error\":\"You do not have access to this debate\"}"
                                    ),
                                    @ExampleObject(
                                            name = "NOT_PARTICIPANT",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":403,\"businessErrorDescription\":\"You are not a participant of this debate\",\"error\":\"You are not a participant of this debate\"}"
                                    ),
                                    @ExampleObject(
                                            name = "OBSERVER_NOT_ALLOWED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":404,\"businessErrorDescription\":\"Observers cannot perform this action\",\"error\":\"Observers cannot perform this action\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"content must not be blank\"]}"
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
                    description = "You can only modify your own content",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "NOT_OWNER",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":405,\"businessErrorDescription\":\"You can only modify your own content\",\"error\":\"You can only modify your own content\"}"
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
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":406,\"businessErrorDescription\":\"Argument not found\",\"error\":\"Argument not found with id: arg-xyz\"}"
                                    ),
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @PutMapping("/{id}/argument/{argId}")
    public ResponseEntity<ArgumentResponse> updateArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument ID", required = true) @PathVariable String argId,
            @RequestBody @Valid ArgumentUpdateRequest request) {
        return ResponseEntity.ok(argumentService.updateArgument(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Delete an argument", description = "Deletes an argument. Only the argument author or a moderator can delete.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Argument deleted successfully"),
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
                    description = "You can only modify your own content",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "NOT_OWNER",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":405,\"businessErrorDescription\":\"You can only modify your own content\",\"error\":\"You can only modify your own content\"}"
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
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":406,\"businessErrorDescription\":\"Argument not found\",\"error\":\"Argument not found with id: arg-xyz\"}"
                                    ),
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @DeleteMapping("/{id}/argument/{argId}")
    public ResponseEntity<Void> deleteArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument ID", required = true) @PathVariable String argId) {
        argumentService.deleteArgument(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Get reactions for an argument", description = "Returns all reactions for a specific argument in a debate.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reactions returned"),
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
                    responseCode = "404",
                    description = "Debate or argument not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "ARGUMENT_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":406,\"businessErrorDescription\":\"Argument not found\",\"error\":\"Argument not found with id: arg-xyz\"}"
                                    ),
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @GetMapping("/{id}/argument/{argId}/reactions")
    public ResponseEntity<List<ReactionResponse>> reactions(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument ID", required = true) @PathVariable String argId) {
        return ResponseEntity.ok(reactionService.getReactionsByArgument(id, argId, currentUser.id()));
    }

    @Operation(summary = "Add a reaction to an argument", description = "Adds a reaction (e.g. LIKE, DISAGREE) to a specific argument. Redis-first write with scheduled MongoDB flush.")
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
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"type must not be null\"]}"
                                    ),
                                    @ExampleObject(
                                            name = "DUPLICATE_REACTION",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":416,\"businessErrorDescription\":\"You have already reacted to this argument\",\"error\":\"You have already reacted to this argument\"}"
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
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":406,\"businessErrorDescription\":\"Argument not found\",\"error\":\"Argument not found with id: arg-xyz\"}"
                                    ),
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @PostMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> addReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument ID", required = true) @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionCacheService.addReaction(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Change reaction on an argument", description = "Updates the current user's reaction type on a specific argument. Redis-first write with scheduled MongoDB flush.")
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"type must not be null\"]}"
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
                    responseCode = "404",
                    description = "Reaction, argument, or debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "REACTION_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":417,\"businessErrorDescription\":\"Reaction not found\",\"error\":\"Reaction not found for argument: arg-xyz\"}"
                                    ),
                                    @ExampleObject(
                                            name = "ARGUMENT_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":406,\"businessErrorDescription\":\"Argument not found\",\"error\":\"Argument not found with id: arg-xyz\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @PutMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> updateReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument ID", required = true) @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionCacheService.updateReaction(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Remove reaction from an argument", description = "Removes the current user's reaction from a specific argument. Redis-first delete with scheduled MongoDB flush.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Reaction removed successfully"),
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
                    responseCode = "404",
                    description = "Reaction, argument, or debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "REACTION_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":417,\"businessErrorDescription\":\"Reaction not found\",\"error\":\"Reaction not found for argument: arg-xyz\"}"
                                    ),
                                    @ExampleObject(
                                            name = "ARGUMENT_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":406,\"businessErrorDescription\":\"Argument not found\",\"error\":\"Argument not found with id: arg-xyz\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @DeleteMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<Void> deleteReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument ID", required = true) @PathVariable String argId) {
        reactionCacheService.deleteReaction(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
