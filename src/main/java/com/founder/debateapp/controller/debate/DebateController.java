package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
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
            @RequestBody @Valid DebateCreateRequest request
    ) {
        return ResponseEntity.ok(debateService.create(request, currentUser));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DebateResponse> getById(@PathVariable Integer id) {
        return ResponseEntity.ok(debateService.getById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DebateResponse> update(
            @PathVariable Integer id,
            @RequestBody @Valid DebateUpdateRequest request
    ) {
        return ResponseEntity.ok(debateService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        debateService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
