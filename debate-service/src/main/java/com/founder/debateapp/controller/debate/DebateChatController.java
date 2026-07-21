package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.ChatPageResponse;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.document.ChatService;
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

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Chat")
public class DebateChatController {

    private final ChatService chatService;

    @Operation(summary = "Get chat messages", description = "Returns chat messages for a debate using cursor-based pagination.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Chat messages returned"),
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
    @GetMapping("/{id}/chat")
    public ResponseEntity<ChatPageResponse> chat(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Cursor for pagination (message ID)") @RequestParam(required = false) String cursor,
            @Parameter(description = "Pagination direction: FORWARD or BACKWARD") @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @Parameter(description = "Number of messages to return") @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(chatService.getMessages(id, currentUser.id(), cursor, direction, limit));
    }

    @Operation(summary = "Send a chat message", description = "Sends a new chat message in a debate. The user must be an accepted participant.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Message sent successfully"),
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
    @PostMapping("/{id}/chat")
    public ResponseEntity<ChatMessageResponse> send(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid ChatMessageRequest request) {
        return ResponseEntity.ok(chatService.sendMessage(id, currentUser.id(), request));
    }

    @Operation(summary = "Edit a chat message", description = "Edits an existing chat message. Only the message author can edit.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Message edited successfully"),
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
                    description = "Debate or message not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "MESSAGE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":407,\"businessErrorDescription\":\"Message not found\",\"error\":\"Message not found with id: 550e8400-e29b-41d4-a716-446655440002\"}"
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
    @PutMapping("/{id}/chat/{msgId}")
    public ResponseEntity<ChatMessageResponse> edit(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Message UUID", example = "550e8400-e29b-41d4-a716-446655440002", required = true) @PathVariable String msgId,
            @RequestBody @Valid ChatMessageEditRequest request) {
        return ResponseEntity.ok(chatService.editMessage(id, msgId, currentUser.id(), request));
    }

    @Operation(summary = "Delete a chat message", description = "Deletes a chat message. Only the message author can delete it.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Message deleted successfully"),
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
                    description = "Debate or message not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "MESSAGE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":407,\"businessErrorDescription\":\"Message not found\",\"error\":\"Message not found with id: 550e8400-e29b-41d4-a716-446655440002\"}"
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
    @DeleteMapping("/{id}/chat/{msgId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Message UUID", example = "550e8400-e29b-41d4-a716-446655440002", required = true) @PathVariable String msgId) {
        chatService.deleteMessage(id, msgId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
