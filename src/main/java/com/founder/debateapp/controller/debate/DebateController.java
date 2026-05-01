package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.core.debate.DebateService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debate")
@RequiredArgsConstructor
@Tag(name = "Debate")
public class DebateController {

    private final DebateService debateService;

    @PostMapping
    public ResponseEntity<DebateResponse> create(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid DebateCreateRequest request) {
        return ResponseEntity.ok(debateService.create(currentUser, request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DebateResponse> update(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid DebateUpdateRequest request) {
        return ResponseEntity.ok(debateService.update(id, currentUser, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<DebateResponse> patch(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid DebatePatchRequest request) {
        return ResponseEntity.ok(debateService.patch(id, currentUser, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        debateService.delete(id, currentUser);
        return ResponseEntity.noContent().build();
    }
}
