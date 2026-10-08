package com.founder.debateservice.controller.debate;

import com.founder.debateservice.dto.request.debate.OpenVoteRequest;
import com.founder.debateservice.dto.request.debate.VoteRequest;
import com.founder.debateservice.dto.request.debate.MvpVoteRequest;
import com.founder.debateservice.dto.response.debate.VoteCountResponse;
import com.founder.debateservice.entity.debate.MvpVoteResult;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.core.vote.VoteService;
import com.founder.debateservice.service.core.vote.MvpVoteService;
import com.founder.debateservice.service.query.DebateQueryService;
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
@Tag(name = "Voting")
public class DebateVoteController {

    private final VoteService voteService;
    private final MvpVoteService mvpVoteService;
    private final DebateQueryService debateQueryService;

    @Operation(summary = "Cast a vote in a debate")
    @PostMapping("/{id}/vote")
    public ResponseEntity<Void> castVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid VoteRequest request) {
        voteService.castVote(id, currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Cast an MVP vote")
    @PostMapping("/{id}/mvp-vote")
    public ResponseEntity<Void> castMvpVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MvpVoteRequest request) {
        mvpVoteService.castVote(id, currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Open voting period")
    @PostMapping("/{id}/vote/open")
    public ResponseEntity<Void> openVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody(required = false) @Valid OpenVoteRequest request) {
        voteService.openVote(id, currentUser.id(), request != null ? request.durationSeconds() : null);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Close voting period")
    @PostMapping("/{id}/vote/close")
    public ResponseEntity<Void> closeVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voteService.closeVote(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get vote results")
    @GetMapping("/{id}/votes")
    public ResponseEntity<VoteCountResponse> votes(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.votes(id, currentUser.id()));
    }

    @Operation(summary = "Get MVP vote results")
    @GetMapping("/{id}/mvp-votes")
    public ResponseEntity<List<MvpVoteResult>> mvpVotes(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.mvpVotes(id, currentUser.id()));
    }
}
