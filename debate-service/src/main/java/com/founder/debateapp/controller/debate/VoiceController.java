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

    @Operation(summary = "Generate LiveKit voice token", description = "Generates a JWT access token for connecting to the LiveKit voice room. Permission (canPublish) is determined by role: CREATOR/MODERATOR always can publish, OBSERVER starts without publish but can be granted mic by a moderator.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token generated successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Access denied or not a participant of this debate",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_ACCESS_DENIED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":402,\"businessErrorDescription\":\"You do not have access to this debate\",\"error\":\"You do not have access to this debate\"}"
                                    ),
                                    @ExampleObject(
                                            name = "NOT_PARTICIPANT",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":403,\"businessErrorDescription\":\"You are not a participant of this debate\",\"error\":\"You are not a participant of this debate\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "503",
                    description = "Voice chat unavailable or LiveKit API error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "VOICE_NOT_AVAILABLE",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":420,\"businessErrorDescription\":\"Voice chat is not available for this debate\",\"error\":\"Voice chat is only available for LIVE debates\"}"
                                    ),
                                    @ExampleObject(
                                            name = "LIVEKIT_API_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":419,\"businessErrorDescription\":\"LiveKit API call failed\",\"error\":\"LiveKit API returned error: rate limit exceeded\"}"
                                    )
                            }
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Internal server error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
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

    @Operation(summary = "Grant mic to participant", description = "Moderator grants mic access to a specific participant.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic granted successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":400,\"businessErrorDescription\":\"Debate not found\",\"error\":\"Debate not found with id: 42\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
    })
    @PostMapping("/{id}/mic/grant")
    public ResponseEntity<Void> grantMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicGrantRequest request) {
        voiceService.grantMic(id, currentUser.id(), request.userId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Revoke mic from participant", description = "Moderator revokes mic access. Creator and moderator cannot be revoked.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic revoked successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
                            )
                    )
            )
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
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                    name = "NOT_PARTICIPANT",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":403,\"businessErrorDescription\":\"You are not a participant of this debate\",\"error\":\"You are not a participant of this debate\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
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

    @Operation(summary = "Grant mic to entire side", description = "Grants mic to all accepted participants on FOR or AGAINST side. Creator/moderator skipped (already have mic).")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic granted to side"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"side must not be null\"]}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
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

    @Operation(summary = "Mute all non-moderators", description = "Mutes all accepted participants except creator and moderator.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "All muted"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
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

    @Operation(summary = "Grant mic to all non-moderators", description = "Grants mic to all accepted participants except creator and moderator.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "All granted"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "UNAUTHORIZED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"error\":\"Unauthorized access\"}"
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
                                    name = "NOT_CREATOR_OR_MODERATOR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}"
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
