package com.founder.debateservice.controller.debate;

import com.founder.debateservice.dto.request.debate.DebateCreateRequest;
import com.founder.debateservice.dto.request.debate.DebatePatchRequest;
import com.founder.debateservice.dto.request.debate.DebateUpdateRequest;
import com.founder.debateservice.dto.request.moderation.DebateModerationReportRequest;
import com.founder.debateservice.dto.response.debate.DebateDetailResponse;
import com.founder.debateservice.dto.response.debate.DebateListResponse;
import com.founder.debateservice.dto.response.debate.TagResponse;
import com.founder.debateservice.dto.response.moderation.DebateModerationReportAcceptedResponse;
import com.founder.debateservice.entity.debate.DebateFormat;
import com.founder.debateservice.entity.debate.DebateStatus;
import com.founder.debateservice.entity.debate.DebateVisibility;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.core.debate.DebateService;
import com.founder.debateservice.service.query.DebateQueryService;
import com.founder.debateservice.service.core.tag.TagService;
import com.founder.debateservice.service.moderation.DebateReportService;
import io.swagger.v3.oas.annotations.Operation;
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
@Tag(name = "Debates")
public class DebateController {

    private final DebateService debateService;
    private final DebateQueryService debateQueryService;
    private final TagService tagService;
    private final DebateReportService reportService;

    @Operation(summary = "Create a new debate")
    @PostMapping
    public ResponseEntity<DebateDetailResponse> create(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid DebateCreateRequest request) {
        return ResponseEntity.ok(debateService.create(currentUser.id(), request));
    }

    @Operation(summary = "Full update a debate")
    @PutMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> update(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid DebateUpdateRequest request) {
        return ResponseEntity.ok(debateService.update(id, currentUser.id(), request));
    }

    @Operation(summary = "Partial update a debate")
    @PatchMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> patch(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid DebatePatchRequest request) {
        return ResponseEntity.ok(debateService.patch(id, currentUser.id(), request));
    }

    @Operation(summary = "Delete a debate")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.delete(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List debates with filters")
    @GetMapping
    public ResponseEntity<Page<DebateListResponse>> list(
            @Parameter(description = "Filter by debate status") @RequestParam(required = false) DebateStatus status,
            @Parameter(description = "Filter by visibility") @RequestParam(required = false) DebateVisibility visibility,
            @Parameter(description = "Filter by debate format") @RequestParam(required = false) DebateFormat format,
            @Parameter(description = "Filter by tags") @RequestParam(required = false) List<String> tags,
            @Parameter(description = "Search term for title/description") @RequestParam(required = false) String search,
            @Parameter(description = "Filter by creator user ID") @RequestParam(required = false) Integer creatorId,
            @Parameter(description = "Filter by club ID") @RequestParam(required = false) Integer clubId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Sort fields: createdAt, scheduledAt, startedAt, title, debateId. Format: field,direction")
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.list(status, visibility, format, tags, search, creatorId,
                clubId, currentUser.id(), pageable));
    }

    @Operation(summary = "List debates a user participated in")
    @GetMapping("/participated")
    public ResponseEntity<Page<DebateListResponse>> listParticipated(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "User ID to filter participated debates by", required = true) @RequestParam Integer userId,
            @Parameter(description = "Sort fields: createdAt, scheduledAt, startedAt, title, debateId")
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.listParticipated(userId, currentUser.id(), pageable));
    }

    @Operation(summary = "Get ongoing live debates")
    @GetMapping("/live")
    public ResponseEntity<List<DebateListResponse>> liveDebates(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Filter by debate format") @RequestParam(required = false) DebateFormat format,
            @Parameter(description = "Filter by visibility") @RequestParam(required = false) DebateVisibility visibility,
            @Parameter(description = "Filter by tags") @RequestParam(required = false) List<String> tags,
            @Parameter(description = "Search term for title/description") @RequestParam(required = false) String search) {
        return ResponseEntity.ok(debateQueryService.liveDebates(format, visibility, tags, search, currentUser.id()));
    }

    @Operation(summary = "List all tags with usage counts")
    @GetMapping("/tags")
    public ResponseEntity<List<TagResponse>> listTags() {
        return ResponseEntity.ok(tagService.listTags());
    }

    @Operation(summary = "Get debate detail by ID")
    @GetMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> detail(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.detail(id, currentUser.id()));
    }

    @Operation(summary = "Report a debate")
    @PostMapping("/{id}/reports")
    public ResponseEntity<DebateModerationReportAcceptedResponse> report(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid DebateModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(reportService.reportDebate(currentUser.id(), id, request));
    }
}
