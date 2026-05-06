package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ChatMessageEditRequest;
import com.founder.debateapp.dto.request.debate.ChatMessageRequest;
import com.founder.debateapp.dto.response.debate.ChatMessageResponse;
import com.founder.debateapp.dto.response.debate.ChatPageResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.document.debate.ChatService;
import com.founder.debateapp.service.document.debate.SessionService;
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
    private final SessionService sessionService;

    @GetMapping("/{id}/chat")
    public ResponseEntity<ChatPageResponse> chat(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @RequestParam(defaultValue = "20") int limit) {
        sessionService.findByDebateIdWithReadAccess(id, currentUser.id());
        return ResponseEntity.ok(chatService.getMessages(id, cursor, direction, limit));
    }

    @PostMapping("/{id}/chat")
    public ResponseEntity<ChatMessageResponse> send(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid ChatMessageRequest request) {
        return ResponseEntity.ok(chatService.sendMessage(id, currentUser.id(), request));
    }

    @PutMapping("/{id}/chat/{msgId}")
    public ResponseEntity<ChatMessageResponse> edit(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String msgId,
            @RequestBody @Valid ChatMessageEditRequest request) {
        return ResponseEntity.ok(chatService.editMessage(id, msgId, currentUser.id(), request));
    }

    @DeleteMapping("/{id}/chat/{msgId}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String msgId) {
        chatService.deleteMessage(id, msgId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
