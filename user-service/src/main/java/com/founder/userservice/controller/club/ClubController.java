package com.founder.userservice.controller.club;

import com.founder.userservice.dto.request.club.ClubCreateRequest;
import com.founder.userservice.dto.request.club.ClubMemberInviteRequest;
import com.founder.userservice.dto.request.club.ClubUpdateRequest;
import com.founder.userservice.dto.request.moderation.ModerationReportRequest;
import com.founder.userservice.dto.response.club.ClubMembershipContextResponse;
import com.founder.userservice.dto.response.club.ClubMembershipResponse;
import com.founder.userservice.dto.response.club.ClubResponse;
import com.founder.userservice.dto.response.moderation.ModerationReportAcceptedResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.club.ClubService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/clubs")
@Tag(name = "Clubs")
public class ClubController {

    private final ClubService clubService;

    @Operation(summary = "Create a club")
    @PostMapping
    public ResponseEntity<ClubResponse> create(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @Valid @RequestBody ClubCreateRequest request) {
        return ResponseEntity.ok(clubService.create(currentUser.id(), request));
    }

    @Operation(summary = "List clubs")
    @GetMapping
    public ResponseEntity<Page<ClubResponse>> list(
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(clubService.list(pageable));
    }

    @Operation(summary = "Search clubs")
    @GetMapping("/search")
    public ResponseEntity<Page<ClubResponse>> search(
            @Parameter(description = "Club title search query") @RequestParam(defaultValue = "")
            @NotBlank(message = "Query must not be blank")
            @Size(min = 2, max = 50, message = "Query must be between 2 and 50 characters")
            String query,
            @ParameterObject @PageableDefault(size = 20, sort = "title") Pageable pageable) {
        return ResponseEntity.ok(clubService.search(query, pageable));
    }

    @Operation(summary = "List clubs joined by a user")
    @GetMapping("/participated")
    public ResponseEntity<Page<ClubResponse>> participated(
            @Parameter(description = "User identifier") @RequestParam Integer userId,
            @Parameter(description = "Club membership role") @RequestParam(required = false) ClubMembershipRole role,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(clubService.participated(userId, role, pageable));
    }

    @Operation(summary = "Get club by id")
    @GetMapping("/{clubId}")
    public ResponseEntity<ClubResponse> get(@Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        return ResponseEntity.ok(clubService.get(clubId));
    }

    @Operation(summary = "Report a club")
    @PostMapping("/{clubId}/reports")
    public ResponseEntity<ModerationReportAcceptedResponse> report(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Club identifier") @PathVariable Integer clubId,
            @Valid @RequestBody ModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(clubService.report(currentUser.id(), clubId, request));
    }

    @Operation(summary = "Report a club banner")
    @PostMapping("/{clubId}/banner/reports")
    public ResponseEntity<ModerationReportAcceptedResponse> reportBanner(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Club identifier") @PathVariable Integer clubId,
            @Valid @RequestBody ModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(clubService.reportBanner(currentUser.id(), clubId, request));
    }

    @Operation(summary = "Update a club")
    @PatchMapping("/{clubId}")
    public ResponseEntity<ClubResponse> update(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                               @Valid @RequestBody ClubUpdateRequest request) {
        return ResponseEntity.ok(clubService.update(currentUser.id(), clubId, request));
    }

    @Operation(summary = "Delete a club")
    @DeleteMapping("/{clubId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal currentUser,
                                       @Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        clubService.delete(currentUser.id(), clubId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove a club as an administrator")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @DeleteMapping("/admin/{clubId}")
    public ResponseEntity<Void> deleteByAdmin(@PathVariable Integer clubId) {
        clubService.deleteByAdmin(clubId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Restore a club as an administrator")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping("/admin/{clubId}/restore")
    public ResponseEntity<Void> restoreByAdmin(@PathVariable Integer clubId) {
        clubService.restore(clubId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Join a club")
    @PostMapping("/{clubId}/join")
    public ResponseEntity<ClubMembershipResponse> join(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        return ResponseEntity.ok(clubService.join(currentUser.id(), clubId));
    }

    @Operation(summary = "Invite a club member")
    @PostMapping("/{clubId}/members/invite")
    public ResponseEntity<ClubMembershipResponse> invite(@AuthenticationPrincipal UserPrincipal currentUser,
                                                         @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                                         @Valid @RequestBody ClubMemberInviteRequest request) {
        return ResponseEntity.ok(clubService.invite(currentUser.id(), clubId, request));
    }

    @Operation(summary = "Search users eligible for a club invitation")
    @GetMapping("/{clubId}/members/invite-search")
    public ResponseEntity<Page<UserSearchResponse>> searchInviteCandidates(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Club identifier") @PathVariable Integer clubId,
            @Parameter(description = "Username or name search query") @RequestParam(defaultValue = "")
            @NotBlank(message = "Query must not be blank")
            @Size(min = 2, max = 50, message = "Query must be between 2 and 50 characters") String query,
            @ParameterObject @PageableDefault(size = 20, sort = "userName") Pageable pageable) {
        return ResponseEntity.ok(clubService.searchInviteCandidates(currentUser.id(), clubId, query, pageable));
    }

    @Operation(summary = "Accept club membership")
    @PostMapping("/{clubId}/members/accept")
    public ResponseEntity<ClubMembershipResponse> accept(@AuthenticationPrincipal UserPrincipal currentUser,
                                                         @Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        return ResponseEntity.ok(clubService.accept(clubId, currentUser.id()));
    }

    @Operation(summary = "Approve club membership")
    @PostMapping("/{clubId}/members/approve/{userId}")
    public ResponseEntity<ClubMembershipResponse> approve(@AuthenticationPrincipal UserPrincipal currentUser,
                                                          @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                                          @Parameter(description = "Target user identifier") @PathVariable Integer userId) {
        return ResponseEntity.ok(clubService.approve(clubId, userId, currentUser.id()));
    }

    @Operation(summary = "Decline club membership")
    @PostMapping("/{clubId}/members/decline")
    public ResponseEntity<Void> decline(@AuthenticationPrincipal UserPrincipal currentUser,
                                        @Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        clubService.decline(clubId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get current club membership context")
    @GetMapping("/{clubId}/members/me")
    public ResponseEntity<ClubMembershipContextResponse> currentMembership(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        return clubService.currentMembership(clubId, currentUser.id())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Leave a club")
    @DeleteMapping("/{clubId}/members/me")
    public ResponseEntity<Void> leave(@AuthenticationPrincipal UserPrincipal currentUser,
                                      @Parameter(description = "Club identifier") @PathVariable Integer clubId) {
        clubService.leave(currentUser.id(), clubId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Kick a club member")
    @PostMapping("/{clubId}/members/{userId}/kick")
    public ResponseEntity<Void> kick(@AuthenticationPrincipal UserPrincipal currentUser,
                                     @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                     @Parameter(description = "Target user identifier") @PathVariable Integer userId) {
        clubService.kick(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Restore a club member")
    @PostMapping("/{clubId}/members/{userId}/unkick")
    public ResponseEntity<Void> unkick(@AuthenticationPrincipal UserPrincipal currentUser,
                                       @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                       @Parameter(description = "Target user identifier") @PathVariable Integer userId) {
        clubService.unkick(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Assign club moderator role")
    @PostMapping("/{clubId}/members/{userId}/moderator")
    public ResponseEntity<Void> assignModerator(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                                @Parameter(description = "Target user identifier") @PathVariable Integer userId) {
        clubService.assignModerator(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove club moderator role")
    @DeleteMapping("/{clubId}/members/{userId}/moderator")
    public ResponseEntity<Void> removeModerator(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @Parameter(description = "Club identifier") @PathVariable Integer clubId,
                                                @Parameter(description = "Target user identifier") @PathVariable Integer userId) {
        clubService.removeModerator(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List club members")
    @GetMapping("/{clubId}/members")
    public ResponseEntity<Page<ClubMembershipResponse>> members(
            @Parameter(description = "Club identifier") @PathVariable Integer clubId,
            @Parameter(description = "Filter by membership status") @RequestParam(required = false) ClubMembershipStatus status,
            @Parameter(description = "Filter by membership roles") @RequestParam(name = "role", required = false) List<ClubMembershipRole> roles,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(clubService.members(clubId, status, roles, pageable));
    }
}
