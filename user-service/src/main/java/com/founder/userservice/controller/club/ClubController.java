package com.founder.userservice.controller.club;

import com.founder.userservice.dto.request.club.ClubCreateRequest;
import com.founder.userservice.dto.request.club.ClubMemberInviteRequest;
import com.founder.userservice.dto.request.club.ClubUpdateRequest;
import com.founder.userservice.dto.response.club.ClubMembershipResponse;
import com.founder.userservice.dto.response.club.ClubResponse;
import com.founder.userservice.entity.club.ClubMembershipRole;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.club.ClubService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/clubs")
public class ClubController {

    private final ClubService clubService;

    @PostMapping
    public ResponseEntity<ClubResponse> create(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @Valid @RequestBody ClubCreateRequest request) {
        return ResponseEntity.ok(clubService.create(currentUser.id(), request));
    }

    @GetMapping
    public ResponseEntity<Page<ClubResponse>> list(
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(clubService.list(pageable));
    }

    @GetMapping("/search")
    public ResponseEntity<Page<ClubResponse>> search(
            @RequestParam(defaultValue = "")
            @NotBlank(message = "Query must not be blank")
            @Size(min = 2, max = 50, message = "Query must be between 2 and 50 characters")
            String query,
            @ParameterObject @PageableDefault(size = 20, sort = "title") Pageable pageable) {
        return ResponseEntity.ok(clubService.search(query, pageable));
    }

    @GetMapping("/participated")
    public ResponseEntity<Page<ClubResponse>> participated(
            @RequestParam Integer userId,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC)
            Pageable pageable) {
        return ResponseEntity.ok(clubService.participated(userId, pageable));
    }

    @GetMapping("/{clubId}")
    public ResponseEntity<ClubResponse> get(@PathVariable Integer clubId) {
        return ResponseEntity.ok(clubService.get(clubId));
    }

    @PatchMapping("/{clubId}")
    public ResponseEntity<ClubResponse> update(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @PathVariable Integer clubId,
                                               @Valid @RequestBody ClubUpdateRequest request) {
        return ResponseEntity.ok(clubService.update(currentUser.id(), clubId, request));
    }

    @DeleteMapping("/{clubId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal UserPrincipal currentUser,
                                       @PathVariable Integer clubId) {
        clubService.delete(currentUser.id(), clubId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{clubId}/join")
    public ResponseEntity<ClubMembershipResponse> join(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @PathVariable Integer clubId) {
        return ResponseEntity.ok(clubService.join(currentUser.id(), clubId));
    }

    @PostMapping("/{clubId}/members/invite")
    public ResponseEntity<ClubMembershipResponse> invite(@AuthenticationPrincipal UserPrincipal currentUser,
                                                         @PathVariable Integer clubId,
                                                         @Valid @RequestBody ClubMemberInviteRequest request) {
        return ResponseEntity.ok(clubService.invite(currentUser.id(), clubId, request));
    }

    @PostMapping("/{clubId}/members/accept")
    public ResponseEntity<ClubMembershipResponse> accept(@AuthenticationPrincipal UserPrincipal currentUser,
                                                         @PathVariable Integer clubId) {
        return ResponseEntity.ok(clubService.accept(clubId, currentUser.id()));
    }

    @PostMapping("/{clubId}/members/approve/{userId}")
    public ResponseEntity<ClubMembershipResponse> approve(@AuthenticationPrincipal UserPrincipal currentUser,
                                                          @PathVariable Integer clubId,
                                                          @PathVariable Integer userId) {
        return ResponseEntity.ok(clubService.approve(clubId, userId, currentUser.id()));
    }

    @PostMapping("/{clubId}/members/decline")
    public ResponseEntity<Void> decline(@AuthenticationPrincipal UserPrincipal currentUser,
                                        @PathVariable Integer clubId) {
        clubService.decline(clubId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{clubId}/members/me")
    public ResponseEntity<Void> leave(@AuthenticationPrincipal UserPrincipal currentUser,
                                      @PathVariable Integer clubId) {
        clubService.leave(currentUser.id(), clubId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{clubId}/members/{userId}/kick")
    public ResponseEntity<Void> kick(@AuthenticationPrincipal UserPrincipal currentUser,
                                     @PathVariable Integer clubId,
                                     @PathVariable Integer userId) {
        clubService.kick(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{clubId}/members/{userId}/unkick")
    public ResponseEntity<Void> unkick(@AuthenticationPrincipal UserPrincipal currentUser,
                                       @PathVariable Integer clubId,
                                       @PathVariable Integer userId) {
        clubService.unkick(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{clubId}/members/{userId}/moderator")
    public ResponseEntity<Void> assignModerator(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @PathVariable Integer clubId,
                                                @PathVariable Integer userId) {
        clubService.assignModerator(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{clubId}/members/{userId}/moderator")
    public ResponseEntity<Void> removeModerator(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @PathVariable Integer clubId,
                                                @PathVariable Integer userId) {
        clubService.removeModerator(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{clubId}/members")
    public ResponseEntity<Page<ClubMembershipResponse>> members(
            @PathVariable Integer clubId,
            @RequestParam(required = false) ClubMembershipStatus status,
            @RequestParam(required = false) ClubMembershipRole role,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(clubService.members(clubId, status, role, pageable));
    }
}
