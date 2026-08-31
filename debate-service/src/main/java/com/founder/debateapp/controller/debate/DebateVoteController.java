package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.OpenVoteRequest;
import com.founder.debateapp.dto.request.debate.VoteRequest;
import com.founder.debateapp.dto.request.debate.MvpVoteRequest;
import com.founder.debateapp.dto.response.debate.VoteCountResponse;
import com.founder.debateapp.entity.debate.MvpVoteResult;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.vote.VoteService;
import com.founder.debateapp.service.core.vote.MvpVoteService;
import com.founder.debateapp.service.query.DebateQueryService;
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
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate Vote")
public class DebateVoteController {

    private final VoteService voteService;
    private final MvpVoteService mvpVoteService;
    private final DebateQueryService debateQueryService;

    @Operation(summary = "Cast a vote in a debate", description = "Allows an accepted observer participant to cast a vote (FOR or AGAINST) in a LIVE debate with an open voting period.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vote cast successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid vote type or request body",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"side must not be null\"]}"
                                    )
                            }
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
                    description = "Debate is not LIVE, only observers can vote, or voting is not open",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_NOT_LIVE",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":401,\"businessErrorDescription\":\"Debate is not live\",\"error\":\"Debate is not live\"}"
                                    ),
                                    @ExampleObject(
                                            name = "ONLY_OBSERVER_CAN_VOTE",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":415,\"businessErrorDescription\":\"Only observers can vote\",\"error\":\"Only participants with OBSERVER side can vote\"}"
                                    ),
                                    @ExampleObject(
                                            name = "VOTING_NOT_OPEN",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":418,\"businessErrorDescription\":\"Voting is not open for this debate\",\"error\":\"Voting has not been opened yet\"}"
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
    @PostMapping("/{id}/vote")
    public ResponseEntity<Void> castVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid VoteRequest request) {
        voteService.castVote(id, currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Cast an MVP vote", description = "Allows an accepted participant to vote for another accepted participant while voting is open.")
    @PostMapping("/{id}/mvp-vote")
    public ResponseEntity<Void> castMvpVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid MvpVoteRequest request) {
        mvpVoteService.castVote(id, currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Open voting period", description = "Opens the voting period for a LIVE debate. Only the debate creator or a moderator can open voting. Optional durationSeconds sets a countdown; omit for no countdown.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Voting period opened successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body or invalid debate status",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"durationSeconds must be positive\"]}"
                                    ),
                                    @ExampleObject(
                                            name = "INVALID_DEBATE_STATUS",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":411,\"businessErrorDescription\":\"Invalid debate status for this operation\",\"error\":\"Voting is already open or debate is not live\"}"
                                    )
                            }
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
                    description = "Debate is not LIVE or only creator/moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_NOT_LIVE",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":401,\"businessErrorDescription\":\"Debate is not live\",\"error\":\"Debate is not live\"}"
                                    ),
                                    @ExampleObject(
                                            name = "NOT_CREATOR_OR_MODERATOR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
    @PostMapping("/{id}/vote/open")
    public ResponseEntity<Void> openVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody(required = false) @Valid OpenVoteRequest request) {
        voteService.openVote(id, currentUser.id(), request != null ? request.durationSeconds() : null);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Close voting period", description = "Closes the voting period for a LIVE debate. Only the debate creator or a moderator can close voting.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Voting period closed successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Voting is already closed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "INVALID_DEBATE_STATUS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":411,\"businessErrorDescription\":\"Invalid debate status for this operation\",\"error\":\"Voting is already closed\"}"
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
                    description = "Debate is not LIVE or only creator/moderator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_NOT_LIVE",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":401,\"businessErrorDescription\":\"Debate is not live\",\"error\":\"Debate is not live\"}"
                                    ),
                                    @ExampleObject(
                                            name = "NOT_CREATOR_OR_MODERATOR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":409,\"businessErrorDescription\":\"Only creator or moderator can perform this action\",\"error\":\"Only creator or moderator can perform this action\"}"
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
    @PostMapping("/{id}/vote/close")
    public ResponseEntity<Void> closeVote(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        voteService.closeVote(id, currentUser.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Get vote results", description = "Returns the vote counts (FOR and AGAINST) for a debate.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vote counts returned"),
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
    @GetMapping("/{id}/votes")
    public ResponseEntity<VoteCountResponse> votes(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.votes(id, currentUser.id()));
    }

    @Operation(summary = "Get MVP vote results", description = "Returns the MVP vote aggregation ordered by vote count descending.")
    @GetMapping("/{id}/mvp-votes")
    public ResponseEntity<List<MvpVoteResult>> mvpVotes(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.mvpVotes(id, currentUser.id()));
    }
}
