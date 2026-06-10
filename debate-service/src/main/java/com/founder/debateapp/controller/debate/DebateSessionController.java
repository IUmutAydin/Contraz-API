package com.founder.debateapp.controller.debate;

import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.debate.DebateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Session")
public class DebateSessionController {

    private final DebateService debateService;

    @Operation(summary = "Start a debate session", description = "Transitions a debate from SCHEDULED or UPCOMING to LIVE. Only the creator can start the session.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate session started successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid state transition"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the debate creator"),
            @ApiResponse(responseCode = "404", description = "Debate not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — debate already started")
    })
    @PostMapping("/{id}/start")
    public ResponseEntity<Void> start(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.start(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "End a debate session", description = "Transitions a LIVE debate to COMPLETED. Only the creator can end the session.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate session ended successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid state transition"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the debate creator"),
            @ApiResponse(responseCode = "404", description = "Debate not found"),
            @ApiResponse(responseCode = "409", description = "Conflict — debate not in LIVE status")
    })
    @PostMapping("/{id}/end")
    public ResponseEntity<Void> end(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.end(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Cancel a debate", description = "Cancels a debate that has not been completed. Only the creator can cancel.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate cancelled successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid state transition"),
            @ApiResponse(responseCode = "401", description = "Unauthorized"),
            @ApiResponse(responseCode = "403", description = "Forbidden — not the debate creator"),
            @ApiResponse(responseCode = "404", description = "Debate not found")
    })
    @PostMapping("/{id}/cancel")
    public ResponseEntity<Void> cancel(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.cancel(id, currentUser.id());
        return ResponseEntity.ok().build();
    }
}
