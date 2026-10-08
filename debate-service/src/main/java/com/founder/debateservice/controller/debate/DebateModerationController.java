package com.founder.debateservice.controller.debate;

import com.founder.debateservice.service.core.debate.DebateService;
import com.founder.debateservice.service.document.ArgumentService;
import com.founder.debateservice.service.document.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Moderation")
@RestController
@RequiredArgsConstructor
@RequestMapping
public class DebateModerationController {

    private final DebateService debateService;
    private final ChatService chatService;
    private final ArgumentService argumentService;

    @Operation(summary = "Remove debate content")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @DeleteMapping("/admin/moderation/content/debates/{debateId}")
    public ResponseEntity<Void> removeDebate(@PathVariable Integer debateId) {
        debateService.deleteByAdmin(debateId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Restore removed debate content")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping("/admin/moderation/content/debates/{debateId}/restore")
    public ResponseEntity<Void> restoreDebate(@PathVariable Integer debateId) {
        debateService.restore(debateId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove chat message content")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @DeleteMapping("/admin/moderation/content/debates/{debateId}/chat/{messageId}")
    public ResponseEntity<Void> removeChatMessage(
            @PathVariable Integer debateId,
            @PathVariable String messageId) {
        chatService.deleteByAdmin(debateId, messageId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Restore removed chat message content")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping("/admin/moderation/content/debates/{debateId}/chat/{messageId}/restore")
    public ResponseEntity<Void> restoreChatMessage(
            @PathVariable Integer debateId,
            @PathVariable String messageId) {
        chatService.restoreMessage(debateId, messageId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove argument content")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @DeleteMapping("/admin/moderation/content/debates/{debateId}/argument/{argumentId}")
    public ResponseEntity<Void> removeArgument(
            @PathVariable Integer debateId,
            @PathVariable String argumentId) {
        argumentService.deleteByAdmin(debateId, argumentId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Restore removed argument content")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping("/admin/moderation/content/debates/{debateId}/argument/{argumentId}/restore")
    public ResponseEntity<Void> restoreArgument(
            @PathVariable Integer debateId,
            @PathVariable String argumentId) {
        argumentService.restoreArgument(debateId, argumentId);
        return ResponseEntity.noContent().build();
    }

}
