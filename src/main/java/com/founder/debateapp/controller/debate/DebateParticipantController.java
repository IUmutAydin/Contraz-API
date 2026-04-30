package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.core.participant.ParticipantService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Participant")
public class DebateParticipantController {

    private final ParticipantService participantService;

    @PostMapping("/{id}/join")
    public ResponseEntity<ParticipantResponse> join(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody(required = false) ParticipantJoinRequest request) {
        return ResponseEntity.ok(participantService.join(id, currentUser, request));
    }

    @PostMapping("/{id}/invite")
    public ResponseEntity<ParticipantResponse> invite(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid ParticipantInviteRequest request) {
        return ResponseEntity.ok(participantService.invite(id, currentUser, request));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ParticipantResponse> accept(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.accept(id, currentUser));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> decline(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        participantService.decline(id, currentUser);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        participantService.leave(id, currentUser);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}/kick/{userId}")
    public ResponseEntity<Void> kick(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        participantService.kick(id, userId, currentUser);
        return ResponseEntity.ok().build();
    }
}
