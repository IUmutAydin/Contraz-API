package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.document.debate.ArgumentService;
import com.founder.debateapp.service.document.debate.ReactionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Action")
public class DebateActionController {

    private final ArgumentService argumentService;
    private final ReactionService reactionService;

    @PostMapping("/{id}/argument")
    public ResponseEntity<ArgumentResponse> addArgument(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid ArgumentCreateRequest request) {
        return ResponseEntity.ok(argumentService.addArgument(id, currentUser, request));
    }

    @PutMapping("/{id}/argument/{argId}")
    public ResponseEntity<ArgumentResponse> updateArgument(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable String argId,
            @RequestBody @Valid ArgumentUpdateRequest request) {
        return ResponseEntity.ok(argumentService.updateArgument(id, argId, currentUser, request));
    }

    @PostMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> addReaction(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionService.addReaction(id, argId, currentUser, request));
    }
}
