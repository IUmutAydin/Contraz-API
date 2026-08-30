package com.founder.userservice.controller.club;

import com.founder.userservice.dto.request.club.ClubCreateRequest;
import com.founder.userservice.dto.request.club.ClubMemberInviteRequest;
import com.founder.userservice.dto.request.club.ClubUpdateRequest;
import com.founder.userservice.dto.response.club.ClubMembershipResponse;
import com.founder.userservice.dto.response.club.ClubResponse;
import com.founder.userservice.entity.club.ClubMembershipStatus;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.club.ClubService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
    public ResponseEntity<Void> invite(@AuthenticationPrincipal UserPrincipal currentUser,
                                       @PathVariable Integer clubId,
                                       @Valid @RequestBody ClubMemberInviteRequest request) {
        clubService.invite(currentUser.id(), clubId, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{clubId}/members/{userId}/accept")
    public ResponseEntity<Void> accept(@AuthenticationPrincipal UserPrincipal currentUser,
                                       @PathVariable Integer clubId,
                                       @PathVariable Integer userId) {
        clubService.accept(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{clubId}/members/{userId}/decline")
    public ResponseEntity<Void> decline(@AuthenticationPrincipal UserPrincipal currentUser,
                                         @PathVariable Integer clubId,
                                         @PathVariable Integer userId) {
        clubService.decline(currentUser.id(), clubId, userId);
        return ResponseEntity.noContent().build();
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
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer clubId,
            @RequestParam(required = false) ClubMembershipStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(clubService.members(currentUser.id(), clubId, status, pageable));
    }
}
