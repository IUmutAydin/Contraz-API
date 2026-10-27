package com.founder.debateservice.controller.debate;

import com.founder.debateservice.dto.request.debate.ChangeSideRequest;
import com.founder.debateservice.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateservice.dto.response.debate.ParticipantContextResponse;
import com.founder.debateservice.dto.response.debate.InviteCandidateResponse;
import com.founder.debateservice.dto.response.debate.ParticipantResponse;
import com.founder.debateservice.entity.debate.ParticipantRole;
import com.founder.debateservice.entity.debate.ParticipantSide;
import com.founder.debateservice.entity.debate.ParticipantStatus;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.core.participant.ParticipantService;
import com.founder.debateservice.service.query.DebateQueryService;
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
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Participants")
public class DebateParticipantController {

    private final ParticipantService participantService;
    private final DebateQueryService debateQueryService;

    @Operation(summary = "List participants of a debate")
    @GetMapping("/{id}/participants")
    public ResponseEntity<Page<ParticipantResponse>> participants(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Filter by participant status") @RequestParam(required = false) ParticipantStatus status,
            @Parameter(description = "Filter by participant roles") @RequestParam(name = "role", required = false) List<ParticipantRole> roles,
            @Parameter(description = "Filter by participant side") @RequestParam(required = false) ParticipantSide side,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.participants(id, currentUser.id(), status, roles, side, pageable));
    }

    @Operation(summary = "Get current participant context")
    @GetMapping("/{id}/participants/me")
    public ResponseEntity<ParticipantContextResponse> currentParticipant(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return participantService.findCurrentParticipant(id, currentUser.id())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Join a debate")
    @PostMapping("/{id}/join")
    public ResponseEntity<ParticipantResponse> join(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.join(id, currentUser.id()));
    }

    @Operation(summary = "Invite a user to a debate")
    @PostMapping("/{id}/invite")
    public ResponseEntity<ParticipantResponse> invite(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid ParticipantInviteRequest request) {
        return ResponseEntity.ok(participantService.invite(id, currentUser.id(), request));
    }

    @Operation(summary = "Search users eligible for a debate invitation")
    @GetMapping("/{id}/participants/invite-search")
    public ResponseEntity<Page<InviteCandidateResponse>> searchInviteCandidates(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Username or name search query") @RequestParam(defaultValue = "")
            @NotBlank(message = "Query must not be blank")
            @Size(min = 2, max = 50, message = "Query must be between 2 and 50 characters") String query,
            @ParameterObject @PageableDefault(size = 20, sort = "userName") Pageable pageable) {
        return ResponseEntity.ok(participantService.searchInviteCandidates(id, currentUser.id(), query, pageable));
    }

    @Operation(summary = "Accept a debate invitation")
    @PostMapping("/{id}/accept")
    public ResponseEntity<ParticipantResponse> accept(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.accept(id, currentUser.id()));
    }

    @Operation(summary = "Approve a pending participant")
    @PostMapping("/{id}/approve/{userId}")
    public ResponseEntity<ParticipantResponse> approve(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to approve", required = true) @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.approve(id, userId, currentUser.id()));
    }

    @Operation(summary = "Decline a debate invitation")
    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> decline(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        participantService.decline(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Leave a debate")
    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        participantService.leave(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Kick a participant from a debate")
    @DeleteMapping("/{id}/kick/{userId}")
    public ResponseEntity<Void> kick(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to kick", required = true) @PathVariable Integer userId) {
        participantService.kick(id, userId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Remove a participant kick")
    @PostMapping("/{id}/unkick/{userId}")
    public ResponseEntity<Void> unkick(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID whose kick should be removed", required = true) @PathVariable Integer userId) {
        participantService.unkickParticipant(id, userId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Assign moderator role")
    @PostMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> assignModerator(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to promote to moderator", required = true) @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.assignModerator(id, userId, currentUser.id()));
    }

    @Operation(summary = "Remove moderator role")
    @DeleteMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> removeModerator(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to demote from moderator", required = true) @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.removeModerator(id, userId, currentUser.id()));
    }

    @Operation(summary = "Change participant side")
    @PatchMapping("/{id}/side/{userId}")
    public ResponseEntity<ParticipantResponse> changeSide(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID whose side will be changed", required = true) @PathVariable Integer userId,
            @RequestBody @Valid ChangeSideRequest request) {
        return ResponseEntity.ok(participantService.changeSide(id, userId, currentUser.id(), request.side()));
    }
}
