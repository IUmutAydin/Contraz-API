package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.document.debate.ChatService;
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

    @PostMapping("/{id}/chat")
    public ResponseEntity<ChatMessageResponse> send(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid ChatMessageRequest request) {
        return ResponseEntity.ok(chatService.sendMessage(id, currentUser, request));
    }

    @PutMapping("/{id}/chat/{msgId}")
    public ResponseEntity<ChatMessageResponse> edit(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable String msgId,
            @RequestBody @Valid ChatMessageEditRequest request) {
        return ResponseEntity.ok(chatService.editMessage(id, msgId, currentUser, request));
    }

    @DeleteMapping("/{id}/chat/{msgId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable String msgId) {
        chatService.deleteMessage(id, msgId, currentUser);
        return ResponseEntity.noContent().build();
    }
}
