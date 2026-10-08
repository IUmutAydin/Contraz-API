package com.founder.debateservice.controller.debate;

import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.core.debate.DebateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Sessions")
public class DebateSessionController {

    private final DebateService debateService;

    @Operation(summary = "Start a debate session")
    @PostMapping("/{id}/start")
    public ResponseEntity<Void> start(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.start(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "End a debate session")
    @PostMapping("/{id}/end")
    public ResponseEntity<Void> end(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.end(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Cancel a debate")
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.cancel(id, currentUser.id());
        return ResponseEntity.ok().build();
    }
}
