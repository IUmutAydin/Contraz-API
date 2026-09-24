package com.founder.userservice.controller.moderation;

import com.founder.userservice.dto.request.moderation.ModerationContentActionRequest;
import com.founder.userservice.dto.request.moderation.ModerationUserActionRequest;
import com.founder.userservice.dto.response.moderation.ModerationContentActionResponse;
import com.founder.userservice.dto.response.moderation.ModerationReportResponse;
import com.founder.userservice.dto.response.moderation.ModerationUserActionResponse;
import com.founder.userservice.entity.moderation.ModerationReportStatus;
import com.founder.userservice.entity.moderation.ModerationTargetType;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.moderation.ModerationContentActionService;
import com.founder.userservice.service.moderation.ModerationReportService;
import com.founder.userservice.service.moderation.ModerationUserActionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Moderation")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/moderation")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class ModerationController {

    private final ModerationReportService reportService;
    private final ModerationContentActionService contentActionService;
    private final ModerationUserActionService userActionService;

    @Operation(summary = "List moderation reports")
    @GetMapping("/reports")
    public ResponseEntity<Page<ModerationReportResponse>> listReports(
            @RequestParam(required = false) ModerationReportStatus status,
            @RequestParam(required = false) Integer reporterUserId,
            @RequestParam(required = false) ModerationTargetType targetType,
            @RequestParam(required = false) String targetId,
            @RequestParam(required = false) Integer targetUserId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(reportService.list(
                status, reporterUserId, targetType, targetId, targetUserId, pageable));
    }

    @Operation(summary = "Get moderation report")
    @GetMapping("/reports/{reportId}")
    public ResponseEntity<ModerationReportResponse> getReport(@PathVariable Integer reportId) {
        return ResponseEntity.ok(reportService.get(reportId));
    }

    @Operation(summary = "Dismiss moderation report")
    @PostMapping("/reports/{reportId}/dismiss")
    public ResponseEntity<Void> dismissReport(@PathVariable Integer reportId) {
        reportService.dismiss(reportId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove reported content")
    @PostMapping("/reports/{reportId}/content-action")
    public ResponseEntity<ModerationContentActionResponse> saveContentAction(
            @PathVariable Integer reportId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ModerationContentActionRequest request) {
        return ResponseEntity.ok(contentActionService.apply(reportId, currentUser.id(), request));
    }

    @Operation(summary = "Apply a user moderation action")
    @PostMapping("/reports/{reportId}/user-action")
    public ResponseEntity<ModerationUserActionResponse> saveUserAction(
            @PathVariable Integer reportId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ModerationUserActionRequest request) {
        return ResponseEntity.ok(userActionService.apply(reportId, currentUser.id(), request));
    }

}
