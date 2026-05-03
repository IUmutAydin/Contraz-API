package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.ChangeSideRequest;
import com.founder.debateapp.dto.request.debate.ParticipantInviteRequest;
import com.founder.debateapp.dto.request.debate.ParticipantJoinRequest;
import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.core.participant.ParticipantService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Participant")
public class DebateParticipantController {

    private final ParticipantService participantService;
    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;

    @GetMapping("/{id}/participants")
    public ResponseEntity<Page<ParticipantResponse>> participants(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) String status,
            Pageable pageable) {
        sessionService.findByDebateIdWithReadAccess(id, currentUser.getId());
        return ResponseEntity.ok(participantDocumentService.getParticipantsPaginated(id, status, pageable));
    }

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

    @PostMapping("/{id}/approve/{userId}")
    public ResponseEntity<ParticipantResponse> approve(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.approve(id, userId, currentUser));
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

    @PostMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> assignModerator(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.assignModerator(id, userId, currentUser));
    }

    @DeleteMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> removeModerator(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.removeModerator(id, userId, currentUser));
    }

    @PatchMapping("/{id}/side/{userId}")
    public ResponseEntity<ParticipantResponse> changeSide(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId,
            @RequestBody @Valid ChangeSideRequest request) {
        return ResponseEntity.ok(participantService.changeSide(id, userId, currentUser, request.side()));
    }
}
