package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.document.debate.ArgumentService;
import com.founder.debateapp.service.document.debate.ReactionService;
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
@Tag(name = "Debate Action")
public class DebateActionController {

    private final ArgumentService argumentService;
    private final ReactionService reactionService;
    private final SessionService sessionService;

    @GetMapping("/{id}/arguments")
    public ResponseEntity<ArgumentPageResponse> arguments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @RequestParam(defaultValue = "20") int limit) {
        sessionService.findByDebateIdWithReadAccess(id, currentUser.id());
        return ResponseEntity.ok(argumentService.getArguments(id, cursor, direction, limit));
    }

    @PostMapping("/{id}/argument")
    public ResponseEntity<ArgumentResponse> addArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid ArgumentCreateRequest request) {
        return ResponseEntity.ok(argumentService.addArgument(id, currentUser.id(), request));
    }

    @PutMapping("/{id}/argument/{argId}")
    public ResponseEntity<ArgumentResponse> updateArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String argId,
            @RequestBody @Valid ArgumentUpdateRequest request) {
        return ResponseEntity.ok(argumentService.updateArgument(id, argId, currentUser.id(), request));
    }

    @PostMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> addReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionService.addReaction(id, argId, currentUser.id(), request));
    }
}
