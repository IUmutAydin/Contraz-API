package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.debate.DebateService;
import com.founder.debateapp.service.query.DebateQueryService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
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
    public ResponseEntity<DebateDetailResponse> create(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid DebateCreateRequest request) {
        return ResponseEntity.ok(debateService.create(currentUser.id(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> update(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid DebateUpdateRequest request) {
        return ResponseEntity.ok(debateService.update(id, currentUser.id(), request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> patch(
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
            @RequestParam(required = false) DebateStatus status,
            @RequestParam(required = false) DebateVisibility visibility,
            @RequestParam(required = false) DebateFormat format,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) String search,
            @Parameter(description = "Sort fields: createdAt, scheduledAt, startedAt, title, debateId. Format: field,direction")
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.list(status, visibility, format, tags, search, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> detail(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.detail(id, currentUser.id()));
    }

    @GetMapping("/live")
    public ResponseEntity<List<DebateListResponse>> liveDebates(
            @RequestParam(required = false) DebateFormat format,
            @RequestParam(required = false) DebateVisibility visibility,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(debateQueryService.liveDebates(format, visibility, tags, search));
    }
}
