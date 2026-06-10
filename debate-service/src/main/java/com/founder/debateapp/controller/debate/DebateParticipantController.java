package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ChangeSideRequest;
import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.participant.ParticipantService;
import com.founder.debateapp.service.query.DebateQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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

import java.util.Objects;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Participant")
public class DebateParticipantController {

    private final ParticipantService participantService;
    private final DebateQueryService debateQueryService;

    @Operation(summary = "List participants of a debate", description = "Returns a paginated list of participants with optional filtering by status, role, and side.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated participant list returned")
    })
    @GetMapping("/{id}/participants")
    public ResponseEntity<Page<ParticipantResponse>> participants(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Filter by participant status") @RequestParam(required = false) ParticipantStatus status,
            @Parameter(description = "Filter by participant role") @RequestParam(required = false) ParticipantRole role,
            @Parameter(description = "Filter by participant side") @RequestParam(required = false) ParticipantSide side,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.participants(id, currentUser.id(), status, role, side, pageable));
    }

    @Operation(summary = "Join a debate", description = "Authenticated user joins the debate as a participant with OBSERVER side.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Joined debate successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request — debate not joinable"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "404", description = "Debate not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — already joined")
    })
    @PostMapping("/{id}/join")
    public ResponseEntity<ParticipantResponse> join(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.join(id, currentUser.id()));
    }

    @Operation(summary = "Invite a user to a debate", description = "Sends an invitation to another user. Only the creator or moderators can invite.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitation sent successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not creator or moderator"),
            @ApiResponse(responseCode = "404", description = "Debate or user not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — user already invited or joined")
    })
    @PostMapping("/{id}/invite")
    public ResponseEntity<ParticipantResponse> invite(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid ParticipantInviteRequest request) {
        return ResponseEntity.ok(participantService.invite(id, currentUser.id(), request));
    }

    @Operation(summary = "Accept a debate invitation", description = "Authenticated user accepts a pending invitation to join the debate.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitation accepted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "404", description = "Debate or invitation not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — invitation already processed")
    })
    @PostMapping("/{id}/accept")
    public ResponseEntity<ParticipantResponse> accept(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.accept(id, currentUser.id()));
    }

    @Operation(summary = "Approve a pending participant", description = "Approves a participant waiting for approval. Only the creator or moderators can approve.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participant approved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not creator or moderator"),
            @ApiResponse(responseCode = "404", description = "Debate or participant not found")
    })
    @PostMapping("/{id}/approve/{userId}")
    public ResponseEntity<ParticipantResponse> approve(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to approve", required = true) @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.approve(id, userId, currentUser.id()));
    }

    @Operation(summary = "Decline a debate invitation", description = "Authenticated user declines a pending invitation.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Invitation declined successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "404", description = "Debate or invitation not found")
    })
    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> decline(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        participantService.decline(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Leave a debate", description = "Authenticated user leaves the debate. Creator or moderator cannot leave without transferring ownership.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Left debate successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "404", description = "Debate or participation not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — owner or moderator cannot leave without transfer")
    })
    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        participantService.leave(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Kick a participant from a debate", description = "Removes a participant from the debate. Only the creator or moderators can kick.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Participant kicked successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not creator or moderator"),
            @ApiResponse(responseCode = "404", description = "Debate or participant not found")
    })
    @DeleteMapping("/{id}/kick/{userId}")
    public ResponseEntity<Void> kick(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to kick", required = true) @PathVariable Integer userId) {
        participantService.kick(id, userId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Assign moderator role", description = "Promotes a participant to moderator. Only the creator can assign moderators.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Moderator assigned successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the debate creator"),
            @ApiResponse(responseCode = "404", description = "Debate or participant not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — user is already a moderator")
    })
    @PostMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> assignModerator(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to promote to moderator", required = true) @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.assignModerator(id, userId, currentUser.id()));
    }

    @Operation(summary = "Remove moderator role", description = "Demotes a moderator back to regular participant. Only the creator can remove moderators.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Moderator removed successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the debate creator"),
            @ApiResponse(responseCode = "404", description = "Debate or participant not found")
    })
    @DeleteMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> removeModerator(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to demote from moderator", required = true) @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.removeModerator(id, userId, currentUser.id()));
    }

    @Operation(summary = "Change participant side", description = "Changes a participant's debate side (FOR, AGAINST, OBSERVER). Only the creator or moderators can change sides.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Side changed successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not creator or moderator"),
            @ApiResponse(responseCode = "404", description = "Debate or participant not found")
    })
    @PatchMapping("/{id}/side/{userId}")
    public ResponseEntity<ParticipantResponse> changeSide(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID whose side will be changed", required = true) @PathVariable Integer userId,
            @RequestBody @Valid ChangeSideRequest request) {
        return ResponseEntity.ok(participantService.changeSide(id, userId, currentUser.id(), request.side()));
    }
}
