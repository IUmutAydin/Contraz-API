package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateapp.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateapp.dto.request.debate.ReactionRequest;
import com.founder.debateapp.dto.response.debate.ArgumentPageResponse;
import com.founder.debateapp.dto.response.debate.ArgumentResponse;
import com.founder.debateapp.dto.response.debate.ReactionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.document.ArgumentService;
import com.founder.debateapp.service.document.ReactionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Action")
public class DebateActionController {

    private final ArgumentService argumentService;
    private final ReactionService reactionService;

    @GetMapping("/{id}/arguments")
    public ResponseEntity<ArgumentPageResponse> arguments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) String cursor,
            @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(argumentService.getArguments(id, currentUser.id(), cursor, direction, limit));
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

    @DeleteMapping("/{id}/argument/{argId}")
    public ResponseEntity<Void> deleteArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String argId) {
        argumentService.deleteArgument(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/argument/{argId}/reactions")
    public ResponseEntity<List<ReactionResponse>> reactions(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String argId) {
        return ResponseEntity.ok(reactionService.getReactionsByArgument(id, argId, currentUser.id()));
    }

    @GetMapping("/{id}/argument/{argId}/reaction-counts")
    public ResponseEntity<Map<String, Integer>> reactionCounts(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable String argId) {
        return ResponseEntity.ok(reactionService.getReactionCountsByArgument(id, argId, currentUser.id()));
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
