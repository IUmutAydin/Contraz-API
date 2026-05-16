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

    @GetMapping("/{id}/participants")
    public ResponseEntity<Page<ParticipantResponse>> participants(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) ParticipantStatus status,
            @RequestParam(required = false) ParticipantRole role,
            @RequestParam(required = false) ParticipantSide side,
            @PageableDefault(size = 50, sort = "createdAt", direction = Sort.Direction.ASC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.participants(id, currentUser.id(), status, role, side, pageable));
    }

    @PostMapping("/{id}/join")
    public ResponseEntity<ParticipantResponse> join(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.join(id, currentUser.id()));
    }

    @PostMapping("/{id}/invite")
    public ResponseEntity<ParticipantResponse> invite(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @RequestBody @Valid ParticipantInviteRequest request) {
        return ResponseEntity.ok(participantService.invite(id, currentUser.id(), request));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<ParticipantResponse> accept(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        return ResponseEntity.ok(participantService.accept(id, currentUser.id()));
    }

    @PostMapping("/{id}/approve/{userId}")
    public ResponseEntity<ParticipantResponse> approve(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.approve(id, userId, currentUser.id()));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<Void> decline(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        participantService.decline(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/leave")
    public ResponseEntity<Void> leave(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id) {
        participantService.leave(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{id}/kick/{userId}")
    public ResponseEntity<Void> kick(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        participantService.kick(id, userId, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @PostMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> assignModerator(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.assignModerator(id, userId, currentUser.id()));
    }

    @DeleteMapping("/{id}/moderator/{userId}")
    public ResponseEntity<ParticipantResponse> removeModerator(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId) {
        return ResponseEntity.ok(participantService.removeModerator(id, userId, currentUser.id()));
    }

    @PatchMapping("/{id}/side/{userId}")
    public ResponseEntity<ParticipantResponse> changeSide(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable Integer id,
            @PathVariable Integer userId,
            @RequestBody @Valid ChangeSideRequest request) {
        return ResponseEntity.ok(participantService.changeSide(id, userId, currentUser.id(), request.side()));
    }
}
