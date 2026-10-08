package com.founder.debateservice.controller.debate;

import com.founder.debateservice.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateservice.dto.request.debate.ChatMessageRequest;
import com.founder.debateservice.dto.request.moderation.DebateModerationReportRequest;
import com.founder.debateservice.dto.response.debate.ChatMessageResponse;
import com.founder.debateservice.dto.response.debate.ChatPageResponse;
import com.founder.debateservice.dto.response.moderation.DebateModerationReportAcceptedResponse;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.document.ChatService;
import com.founder.debateservice.service.moderation.DebateReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Chat")
public class DebateChatController {

    private final ChatService chatService;
    private final DebateReportService reportService;

    @Operation(summary = "Get chat messages")
    @GetMapping("/{id}/chat")
    public ResponseEntity<ChatPageResponse> chat(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Cursor for pagination (message ID)") @RequestParam(required = false) String cursor,
            @Parameter(description = "Pagination direction: FORWARD or BACKWARD") @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @Parameter(description = "Number of messages to return") @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(chatService.getMessages(id, currentUser.id(), cursor, direction, limit));
    }

    @Operation(summary = "Send a chat message")
    @PostMapping("/{id}/chat")
    public ResponseEntity<ChatMessageResponse> send(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid ChatMessageRequest request) {
        return ResponseEntity.ok(chatService.sendMessage(id, currentUser.id(), request));
    }

    @Operation(summary = "Edit a chat message")
    @PutMapping("/{id}/chat/{msgId}")
    public ResponseEntity<ChatMessageResponse> edit(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Message UUID", example = "550e8400-e29b-41d4-a716-446655440002", required = true) @PathVariable String msgId,
            @RequestBody @Valid ChatMessageEditRequest request) {
        return ResponseEntity.ok(chatService.editMessage(id, msgId, currentUser.id(), request));
    }

    @Operation(summary = "Delete a chat message")
    @DeleteMapping("/{id}/chat/{msgId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Message UUID", example = "550e8400-e29b-41d4-a716-446655440002", required = true) @PathVariable String msgId) {
        chatService.deleteMessage(id, msgId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Report a chat message")
    @PostMapping("/{id}/chat/{msgId}/reports")
    public ResponseEntity<DebateModerationReportAcceptedResponse> report(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Message UUID", required = true) @PathVariable String msgId,
            @RequestBody @Valid DebateModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(reportService.reportChatMessage(currentUser.id(), id, msgId, request));
    }
}
