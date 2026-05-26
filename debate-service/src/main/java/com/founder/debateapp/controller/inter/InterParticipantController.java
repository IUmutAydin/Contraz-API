package com.founder.debateapp.controller.inter;

import com.founder.debateapp.dto.response.debate.ParticipantResponse;
import com.founder.debateapp.service.core.participant.ParticipantService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/debates")
@RequiredArgsConstructor
public class InterParticipantController {

    private final ParticipantService participantService;

    @GetMapping("/{debateId}/participants/{userId}")
    public ResponseEntity<ParticipantResponse> getParticipant(
            @PathVariable Integer debateId,
            @PathVariable Integer userId) {
        return ResponseEntity.ofNullable(participantService.getParticipant(debateId, userId));
    }
}
