package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ChangeSideRequest;
import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.response.debate.ParticipantContextResponse;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.debate.ParticipantRole;
import com.founder.debateapp.entity.debate.ParticipantSide;
import com.founder.debateapp.entity.debate.ParticipantStatus;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.participant.ParticipantService;
import com.founder.debateapp.service.query.DebateQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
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
            @ApiResponse(responseCode = "200", description = "Paginated participant list returned"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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

    @Operation(
            summary = "Get current participant context",
            description = "Returns the PostgreSQL participant status, role, and side for the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Participant context returned",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ParticipantContextResponse.class)
                    )
            ),
            @ApiResponse(responseCode = "204", description = "Authenticated user has no participant record"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class)
                    )
            )
    })
    @GetMapping("/{id}/participants/me")
    public ResponseEntity<ParticipantContextResponse> currentParticipant(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return participantService.findCurrentParticipant(id, currentUser.id())
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Join a debate", description = "Joins a DRAFT, SCHEDULED, or LIVE debate with OBSERVER side. PUBLIC debates return ACCEPTED; INVITE_ONLY debates return JOIN_REQUESTED.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Joined debate successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Debate is not joinable or the user already has an active participant record",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "PARTICIPANT_CONFLICT",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"PARTICIPANT_CONFLICT\",\"businessErrorCode\":411,\"message\":\"Participant is already in this debate\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "PARTICIPANT_STATE_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"PARTICIPANT_STATE_INVALID\",\"businessErrorCode\":414,\"message\":\"Invalid participant state for this operation\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body or the user already has an active participant record",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
                                    ),
                                    @ExampleObject(
                                            name = "PARTICIPANT_CONFLICT",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"PARTICIPANT_CONFLICT\",\"businessErrorCode\":411,\"message\":\"Participant is already in this debate\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "MANAGEMENT_PERMISSION_REQUIRED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "INVITATION_NOT_ALLOWED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"INVITATION_NOT_ALLOWED\",\"businessErrorCode\":417,\"message\":\"User cannot be invited to this debate\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(
                    responseCode = "400",
                    description = "You already have a pending join request",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "PARTICIPANT_CONFLICT",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"PARTICIPANT_CONFLICT\",\"businessErrorCode\":411,\"message\":\"Participant is already in this debate\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "MANAGEMENT_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> decline(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        participantService.decline(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Leave a debate", description = "An accepted participant leaves the debate. A moderator is demoted to PARTICIPANT; the creator keeps the CREATOR role while their status becomes LEFT.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Left debate successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Authenticated user is not a participant of this debate",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "PARTICIPATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"PARTICIPATION_REQUIRED\",\"businessErrorCode\":410,\"message\":\"You are not a participant of this debate\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(responseCode = "200", description = "Participant kicked successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Cannot remove creator role",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "CREATOR_ROLE_PROTECTED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"CREATOR_ROLE_PROTECTED\",\"businessErrorCode\":416,\"message\":\"Cannot remove creator role\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "MANAGEMENT_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @DeleteMapping("/{id}/kick/{userId}")
    public ResponseEntity<Void> kick(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID to kick", required = true) @PathVariable Integer userId) {
        participantService.kick(id, userId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Remove a participant kick", description = "Removes the kicked status from a participant. Only the creator or moderators can perform this action.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Participant kick removed successfully"),
            @ApiResponse(responseCode = "400", description = "Participant is not kicked", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ExceptionResponse.class))),
            @ApiResponse(responseCode = "403", description = "Only creator or moderator can perform this action", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ExceptionResponse.class))),
            @ApiResponse(responseCode = "404", description = "Debate or participant not found", content = @Content(mediaType = "application/json", schema = @Schema(implementation = ExceptionResponse.class)))
    })
    @PostMapping("/{id}/unkick/{userId}")
    public ResponseEntity<Void> unkick(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "User ID whose kick should be removed", required = true) @PathVariable Integer userId) {
        participantService.unkickParticipant(id, userId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Assign moderator role", description = "Promotes a participant to moderator. Only the creator can assign moderators.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Moderator assigned successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Only an accepted participant can be assigned as moderator",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "PARTICIPANT_STATE_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"PARTICIPANT_STATE_INVALID\",\"businessErrorCode\":414,\"message\":\"Invalid participant state for this operation\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only the creator can perform this action, or the target is not a participant",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "CREATOR_PERMISSION_REQUIRED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CREATOR_PERMISSION_REQUIRED\",\"businessErrorCode\":405,\"message\":\"Only the creator can perform this action\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "PARTICIPATION_REQUIRED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"PARTICIPATION_REQUIRED\",\"businessErrorCode\":410,\"message\":\"You are not a participant of this debate\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(responseCode = "200", description = "Moderator removed successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "The target participant is not a moderator",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "PARTICIPANT_STATE_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"PARTICIPANT_STATE_INVALID\",\"businessErrorCode\":414,\"message\":\"Invalid participant state for this operation\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only the creator can perform this action, or the target is not a participant",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "CREATOR_PERMISSION_REQUIRED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CREATOR_PERMISSION_REQUIRED\",\"businessErrorCode\":405,\"message\":\"Only the creator can perform this action\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "PARTICIPATION_REQUIRED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"PARTICIPATION_REQUIRED\",\"businessErrorCode\":410,\"message\":\"You are not a participant of this debate\",\"path\":\"/api/v1/resource\"}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only creator or moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "MANAGEMENT_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"MANAGEMENT_PERMISSION_REQUIRED\",\"businessErrorCode\":406,\"message\":\"Only creator or moderator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "DEBATE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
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
