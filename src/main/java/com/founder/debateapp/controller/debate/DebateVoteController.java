package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.core.vote.VoteService;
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

    @PostMapping("/{id}/vote")
    public ResponseEntity<Void> castVote(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid VoteRequest request) {
        voteService.castVote(id, currentUser, request);
        return ResponseEntity.ok().build();
    }
}
