package com.founder.debateapp.controller.debate;

import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.debate.DebateService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Session")
public class DebateSessionController {

    private final DebateService debateService;

    @PostMapping("/{id}/start")
    public ResponseEntity<Void> start(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        debateService.start(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/end")
    public ResponseEntity<Void> end(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        debateService.end(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        debateService.cancel(id, currentUser.id());
        return ResponseEntity.ok().build();
    }
}
