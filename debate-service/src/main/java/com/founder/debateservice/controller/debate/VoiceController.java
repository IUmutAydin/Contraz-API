package com.founder.debateservice.controller.debate;

import com.founder.debateservice.dto.request.debate.MicGrantRequest;
import com.founder.debateservice.dto.request.debate.MicTeamRequest;
import com.founder.debateservice.dto.response.debate.VoiceTokenResponse;
import com.founder.debateservice.security.UserPrincipal;
import com.founder.debateservice.service.livekit.VoiceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
@Tag(name = "Voice")
public class VoiceController {

    private final VoiceService voiceService;

    @Operation(summary = "Generate LiveKit voice token")
    @PostMapping("/{id}/voice/token")
    public ResponseEntity<VoiceTokenResponse> getVoiceToken(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(voiceService.generateToken(id, currentUser.id()));
    }

    @Operation(summary = "Refresh LiveKit voice token")
    @PostMapping("/{id}/voice/token/refresh")
    public ResponseEntity<VoiceTokenResponse> refreshVoiceToken(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(voiceService.refreshToken(id, currentUser.id()));
    }

    @Operation(summary = "Grant mic to participant")
    @PostMapping("/{id}/mic/grant")
    public ResponseEntity<Void> grantMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicGrantRequest request) {
        voiceService.grantMic(id, currentUser.id(), request.userId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Revoke mic from participant")
    @PostMapping("/{id}/mic/revoke")
    public ResponseEntity<Void> revokeMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicGrantRequest request) {
        voiceService.revokeMic(id, currentUser.id(), request.userId());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Raise hand (request mic)")
    @PostMapping("/{id}/mic/request")
    public ResponseEntity<Void> requestMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.requestMic(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Lower hand")
    @PostMapping("/{id}/voice/hand/lower")
    public ResponseEntity<Void> lowerHand(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.lowerHand(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Clear participant raised hand (moderator)")
    @PostMapping("/{id}/voice/hand/{userId}/clear")
    public ResponseEntity<Void> clearHand(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @Parameter(description = "Target user ID", required = true) @PathVariable Integer userId) {
        voiceService.clearHand(id, currentUser.id(), userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Grant mic to entire side")
    @PostMapping("/{id}/mic/team")
    public ResponseEntity<Void> teamMic(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MicTeamRequest request) {
        voiceService.teamMic(id, currentUser.id(), request.side());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Mute all non-moderators")
    @PostMapping("/{id}/mic/mute-all")
    public ResponseEntity<Void> muteAll(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.muteAll(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Grant mic to all non-moderators")
    @PostMapping("/{id}/mic/grant-all")
    public ResponseEntity<Void> grantAll(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voiceService.grantAll(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }
}
