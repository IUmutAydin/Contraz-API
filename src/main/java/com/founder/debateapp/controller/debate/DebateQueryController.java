package com.founder.debateapp.controller.debate;

import com.founder.debateapp.document.debate.DebateSessionDocument;
import com.founder.debateapp.dto.response.debate.*;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.exception.error.debate.DebateAccessDeniedException;
import com.founder.debateapp.exception.error.debate.DebateNotFoundException;
import com.founder.debateapp.mapper.DocumentMapper;
import com.founder.debateapp.service.document.debate.ArgumentService;
import com.founder.debateapp.service.document.debate.ChatService;
import com.founder.debateapp.service.document.debate.ParticipantDocumentService;
import com.founder.debateapp.service.document.debate.SessionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Query")
public class DebateQueryController {

    private final SessionService sessionService;
    private final ParticipantDocumentService participantDocumentService;
    private final ArgumentService argumentService;
    private final ChatService chatService;
    private final DocumentMapper documentMapper;

    @GetMapping
    public ResponseEntity<Page<DebateListResponse>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String visibility,
            @RequestParam(required = false) String format,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(required = false) String search,
            Pageable pageable) {
        var page = sessionService.search(status, visibility, format, tags, search, true, pageable);
        var mapped = page.map(doc -> documentMapper.toListResponse(
                doc, participantDocumentService.countAcceptedParticipants(doc.getDebateId())));
        return ResponseEntity.ok(mapped);
    }

    @GetMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> detail(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        var doc = sessionService.findByDebateIdOrThrow(id);
        checkReadAccess(doc, currentUser.getId());
        var response = documentMapper.toDetailResponse(
                doc, participantDocumentService.countAcceptedParticipants(doc.getDebateId()));
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}/participants")
    public ResponseEntity<Page<ParticipantResponse>> participants(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            Pageable pageable) {
        var session = sessionService.findByDebateIdOrThrow(id);
        checkReadAccess(session, currentUser.getId());
        return ResponseEntity.ok(participantDocumentService.getParticipantsPaginated(id, pageable));
    }

    @GetMapping("/{id}/arguments")
    public ResponseEntity<ArgumentPageResponse> arguments(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(defaultValue = "BEFORE") String direction) {
        var session = sessionService.findByDebateIdOrThrow(id);
        checkReadAccess(session, currentUser.getId());
        return ResponseEntity.ok(argumentService.getArguments(id, cursor, direction, limit));
    }

    @GetMapping("/{id}/chat")
    public ResponseEntity<ChatPageResponse> chat(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") int limit,
            @RequestParam(defaultValue = "BEFORE") String direction) {
        var session = sessionService.findByDebateIdOrThrow(id);
        checkReadAccess(session, currentUser.getId());
        return ResponseEntity.ok(chatService.getMessages(id, cursor, direction, limit));
    }

    @GetMapping("/{id}/votes")
    public ResponseEntity<VoteCountResponse> votes(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Integer id) {
        var session = sessionService.findByDebateIdOrThrow(id);
        checkReadAccess(session, currentUser.getId());
        long count = participantDocumentService.countAcceptedParticipants(id);
        return ResponseEntity.ok(new VoteCountResponse(count, 0, count));
    }

    private void checkReadAccess(DebateSessionDocument doc, Integer userId) {
        var visibility = doc.getVisibility();
        if ("PUBLIC".equals(visibility)) return;
        if ("INVITE_ONLY".equals(visibility)) {
            if (!participantDocumentService.isInvited(doc.getDebateId(), userId)) {
                throw new DebateAccessDeniedException();
            }
            return;
        }
        if ("PRIVATE".equals(visibility)) {
            if (!participantDocumentService.isParticipant(doc.getDebateId(), userId)) {
                throw new DebateAccessDeniedException();
            }
        }
    }
}
