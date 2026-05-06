package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.DebateResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.debate.DebateService;
import com.founder.debateapp.service.query.DebateQueryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate")
public class DebateController {

    private final DebateService debateService;
    private final DebateQueryService debateQueryService;

    @PostMapping
    public ResponseEntity<DebateResponse> create(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid DebateCreateRequest request) {
        return ResponseEntity.ok(debateService.create(currentUser.id(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DebateResponse> update(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid DebateUpdateRequest request) {
        return ResponseEntity.ok(debateService.update(id, currentUser.id(), request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<DebateResponse> patch(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid DebatePatchRequest request) {
        return ResponseEntity.ok(debateService.patch(id, currentUser.id(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        debateService.delete(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public ResponseEntity<Page<DebateListResponse>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) String search,
            Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.list(status, visibility, format, tags, search, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> detail(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.detail(id, currentUser.id()));
    }

    @GetMapping("/live")
    public ResponseEntity<List<DebateListResponse>> liveDebates() {
        return ResponseEntity.ok(debateQueryService.liveDebates());
    }
}
