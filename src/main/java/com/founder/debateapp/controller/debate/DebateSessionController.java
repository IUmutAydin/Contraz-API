package com.founder.debateapp.controller.debate;

import com.founder.debateapp.entity.user.User;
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
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        debateService.start(id, currentUser);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/end")
    public ResponseEntity<Void> end(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        debateService.end(id, currentUser);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        debateService.cancel(id, currentUser);
        return ResponseEntity.ok().build();
    }
}
