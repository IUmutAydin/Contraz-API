package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.OpenVoteRequest;
import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.query.DebateQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@Tag(name = "Debate Vote")
public class DebateVoteController {

    private final VoteService voteService;
    private final DebateQueryService debateQueryService;

    @Operation(summary = "Cast a vote in a debate", description = "Allows an accepted observer participant to cast a vote (FOR or AGAINST) in a debate with an open voting period.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vote cast successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid vote type or request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Voting period is not open or user is not an observer"),
            @ApiResponse(responseCode = "404", description = "Debate not found"),
            @ApiResponse(responseCode = "409", description = "User has already voted")
    })
    @PostMapping("/{id}/vote")
    public ResponseEntity<Void> castVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid VoteRequest request) {
        voteService.castVote(id, currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Open voting period", description = "Opens the voting period for a debate. Only the debate creator or a moderator can open voting. Optional durationSeconds sets a countdown; omit for no countdown.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Voting period opened successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the creator or moderator"),
            @ApiResponse(responseCode = "404", description = "Debate not found"),
            @ApiResponse(responseCode = "409", description = "Voting period is already open")
    })
    @PostMapping("/{id}/vote/open")
    public ResponseEntity<Void> openVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody(required = false) @Valid OpenVoteRequest request) {
        voteService.openVote(id, currentUser.id(), request != null ? request.durationSeconds() : null);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Close voting period", description = "Closes the voting period for a debate. Only the debate creator or a moderator can close voting.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Voting period closed successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the creator or moderator"),
            @ApiResponse(responseCode = "404", description = "Debate not found"),
            @ApiResponse(responseCode = "409", description = "Voting period is not open")
    })
    @PostMapping("/{id}/vote/close")
    public ResponseEntity<Void> closeVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voteService.closeVote(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get vote results", description = "Returns the vote counts (FOR and AGAINST) for a debate.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vote counts returned")
    })
    @GetMapping("/{id}/votes")
    public ResponseEntity<VoteCountResponse> votes(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.votes(id, currentUser.id()));
    }
}
