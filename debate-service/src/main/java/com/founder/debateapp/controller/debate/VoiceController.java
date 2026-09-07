package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.MicGrantRequest;
import com.founder.debateapp.dto.request.debate.MicTeamRequest;
import com.founder.debateapp.dto.response.debate.VoiceTokenResponse;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.livekit.VoiceService;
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
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Voice Chat")
public class VoiceController {

    private final VoiceService voiceService;

    @Operation(summary = "Generate LiveKit voice token", description = "Generates a LiveKit JWT locally for a cached participant. The participant must be ACCEPTED, unless their role is CREATOR. Publish permission is derived from the cached role and status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token generated successfully"),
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
                    description = "The user is not cached as an eligible participant",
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
    @PostMapping("/{id}/voice/token")
    public ResponseEntity<VoiceTokenResponse> getVoiceToken(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(voiceService.generateToken(id, currentUser.id()));
    }

    @Operation(summary = "Grant mic to participant", description = "A creator or moderator grants mic access to a cached participant. The target must be ACCEPTED.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic granted successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request body or target participant status", content = @Content(schema = @Schema(implementation = ExceptionResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(responseCode = "403", description = "Caller lacks moderation permission or target is not cached as a participant", content = @Content(schema = @Schema(implementation = ExceptionResponse.class))),
            @ApiResponse(responseCode = "503", description = "LiveKit API call failed", content = @Content(schema = @Schema(implementation = ExceptionResponse.class)))
    })
    @PostMapping("/{id}/mic/grant")
    public ResponseEntity<Void> grantMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicGrantRequest request) {
        voiceService.grantMic(id, currentUser.id(), request.userId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Revoke mic from participant", description = "A creator or moderator revokes mic access from a cached participant. Creator and moderator targets cannot be revoked.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic revoked successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid request body or target role", content = @Content(schema = @Schema(implementation = ExceptionResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(responseCode = "403", description = "Caller lacks moderation permission or target is not cached as a participant", content = @Content(schema = @Schema(implementation = ExceptionResponse.class))),
            @ApiResponse(responseCode = "503", description = "LiveKit API call failed", content = @Content(schema = @Schema(implementation = ExceptionResponse.class)))
    })
    @PostMapping("/{id}/mic/revoke")
    public ResponseEntity<Void> revokeMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicGrantRequest request) {
        voiceService.revokeMic(id, currentUser.id(), request.userId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Raise hand (request mic)", description = "Accepted participants can request mic.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic request sent"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Cached participant is not ACCEPTED",
                    content = @Content(schema = @Schema(implementation = ExceptionResponse.class))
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
                    description = "You are not a participant of this debate",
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
                    responseCode = "503",
                    description = "LiveKit API call failed",
                    content = @Content(schema = @Schema(implementation = ExceptionResponse.class))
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
    @PostMapping("/{id}/mic/request")
    public ResponseEntity<Void> requestMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.requestMic(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Grant mic to entire side", description = "Grants mic to cached non-moderator participants on the selected FOR or AGAINST side and revokes it from the other sides. Creator and moderator roles are skipped.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic granted to side"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body or OBSERVER side",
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
                    responseCode = "503",
                    description = "LiveKit API call failed",
                    content = @Content(schema = @Schema(implementation = ExceptionResponse.class))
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
    @PostMapping("/{id}/mic/team")
    public ResponseEntity<Void> teamMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicTeamRequest request) {
        voiceService.teamMic(id, currentUser.id(), request.side());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Mute all non-moderators", description = "Mutes all cached participants except creator and moderator. Only a creator or moderator can perform this action.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "All muted"),
            @ApiResponse(responseCode = "503", description = "LiveKit API call failed", content = @Content(schema = @Schema(implementation = ExceptionResponse.class))),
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
    @PostMapping("/{id}/mic/mute-all")
    public ResponseEntity<Void> muteAll(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.muteAll(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Grant mic to all non-moderators", description = "Grants mic to all cached participants except creator and moderator. Only a creator or moderator can perform this action.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "All granted"),
            @ApiResponse(responseCode = "503", description = "LiveKit API call failed", content = @Content(schema = @Schema(implementation = ExceptionResponse.class))),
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
    @PostMapping("/{id}/mic/grant-all")
    public ResponseEntity<Void> grantAll(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.grantAll(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
