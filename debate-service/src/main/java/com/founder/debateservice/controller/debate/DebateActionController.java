package com.founder.debateservice.controller.debate;

import com.founder.debateservice.dto.request.debate.ArgumentCreateRequest;
import com.founder.debateservice.dto.request.debate.ArgumentUpdateRequest;
import com.founder.debateservice.dto.request.debate.ReactionRequest;
import com.founder.debateservice.dto.request.moderation.DebateModerationReportRequest;
import com.founder.debateservice.dto.response.debate.ArgumentPageResponse;
import com.founder.debateservice.dto.response.debate.ArgumentResponse;
import com.founder.debateservice.dto.response.debate.ReactionResponse;
import com.founder.debateservice.dto.response.moderation.DebateModerationReportAcceptedResponse;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.document.ArgumentService;
import com.founder.debateservice.service.document.ReactionService;
import com.founder.debateservice.service.query.DebateQueryService;
import com.founder.debateservice.service.redis.ReactionCacheService;
import com.founder.debateservice.service.moderation.DebateReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@Tag(name = "Debate Actions")
public class DebateActionController {

    private final ArgumentService argumentService;
    private final DebateQueryService debateQueryService;
    private final ReactionService reactionService;
    private final ReactionCacheService reactionCacheService;
    private final DebateReportService reportService;

    @Operation(summary = "Get arguments for a debate")
    @GetMapping("/{id}/arguments")
    public ResponseEntity<ArgumentPageResponse> arguments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Cursor for pagination (argument UUID)", example = "550e8400-e29b-41d4-a716-446655440000") @RequestParam(required = false) String cursor,
            @Parameter(description = "Pagination direction: FORWARD or BACKWARD") @RequestParam(required = false, defaultValue = "BEFORE") String direction,
            @Parameter(description = "Number of arguments to return") @RequestParam(defaultValue = "20") int limit) {
        return ResponseEntity.ok(debateQueryService.arguments(id, currentUser.id(), cursor, direction, limit));
    }

    @Operation(summary = "Create an argument")
    @PostMapping("/{id}/argument")
    public ResponseEntity<ArgumentResponse> addArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid ArgumentCreateRequest request) {
        return ResponseEntity.ok(argumentService.addArgument(id, currentUser.id(), request));
    }

    @Operation(summary = "Edit an argument")
    @PutMapping("/{id}/argument/{argId}")
    public ResponseEntity<ArgumentResponse> updateArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId,
            @RequestBody @Valid ArgumentUpdateRequest request) {
        return ResponseEntity.ok(argumentService.updateArgument(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Delete an argument")
    @DeleteMapping("/{id}/argument/{argId}")
    public ResponseEntity<Void> deleteArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId) {
        argumentService.deleteArgument(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Report an argument")
    @PostMapping("/{id}/argument/{argId}/reports")
    public ResponseEntity<DebateModerationReportAcceptedResponse> reportArgument(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", required = true) @PathVariable String argId,
            @RequestBody @Valid DebateModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(reportService.reportArgument(currentUser.id(), id, argId, request));
    }

    @Operation(summary = "Get reactions for an argument")
    @GetMapping("/{id}/argument/{argId}/reactions")
    public ResponseEntity<List<ReactionResponse>> reactions(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId) {
        return ResponseEntity.ok(reactionService.getReactionsByArgument(id, argId, currentUser.id()));
    }

    @Operation(summary = "Add a reaction to an argument")
    @PostMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> addReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionCacheService.addReaction(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Change reaction on an argument")
    @PutMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<ReactionResponse> updateReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId,
            @RequestBody @Valid ReactionRequest request) {
        return ResponseEntity.ok(reactionCacheService.updateReaction(id, argId, currentUser.id(), request));
    }

    @Operation(summary = "Remove reaction from an argument")
    @DeleteMapping("/{id}/argument/{argId}/react")
    public ResponseEntity<Void> deleteReaction(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Argument UUID", example = "550e8400-e29b-41d4-a716-446655440000", required = true) @PathVariable String argId) {
        reactionCacheService.deleteReaction(id, argId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
