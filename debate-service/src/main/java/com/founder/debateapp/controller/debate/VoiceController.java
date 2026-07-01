package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.MicGrantRequest;
import com.founder.debateapp.dto.request.debate.MicTeamRequest;
import com.founder.debateapp.dto.response.debate.VoiceTokenResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.livekit.VoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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

    @Operation(summary = "Generate LiveKit voice token", description = "Generates a JWT access token for connecting to the LiveKit voice room. Permission (canPublish) is determined by role: CREATOR/MODERATOR always can publish, OBSERVER cannot publish.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token generated successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Not an accepted participant"),
            @ApiResponse(responseCode = "404", description = "Debate not found")
    })
    @PostMapping("/{id}/voice/token")
    public ResponseEntity<VoiceTokenResponse> getVoiceToken(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(voiceService.generateToken(id, currentUser.id()));
    }

    @Operation(summary = "Grant mic to participant", description = "Moderator grants mic access to a specific participant. Observers cannot receive mic access.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic granted successfully"),
            @ApiResponse(responseCode = "403", description = "Not creator/moderator, or target is observer"),
            @ApiResponse(responseCode = "404", description = "Debate or target participant not found")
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
            @ApiResponse(responseCode = "403", description = "Not creator/moderator, or target is creator/moderator")
    })
    @PostMapping("/{id}/mic/revoke")
    public ResponseEntity<Void> revokeMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicGrantRequest request) {
        voiceService.revokeMic(id, currentUser.id(), request.userId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Raise hand (request mic)", description = "Accepted non-observer participants can request mic. Observers cannot request mic.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Mic request sent"),
            @ApiResponse(responseCode = "403", description = "Not accepted participant, or observer")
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
            @ApiResponse(responseCode = "400", description = "Invalid side"),
            @ApiResponse(responseCode = "403", description = "Not creator/moderator")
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
            @ApiResponse(responseCode = "403", description = "Not creator/moderator")
    })
    @PostMapping("/{id}/mic/mute-all")
    public ResponseEntity<Void> muteAll(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.muteAll(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
