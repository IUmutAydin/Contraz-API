package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.query.DebateQueryService;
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

    @PostMapping("/{id}/vote")
    public ResponseEntity<Void> castVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid VoteRequest request) {
        voteService.castVote(id, currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/vote/open")
    public ResponseEntity<Void> openVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        voteService.openVote(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/vote/close")
    public ResponseEntity<Void> closeVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        voteService.closeVote(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{id}/votes")
    public ResponseEntity<VoteCountResponse> votes(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.votes(id, currentUser.id()));
    }
}
