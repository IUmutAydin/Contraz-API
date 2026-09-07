package com.founder.debateapp.controller.debate;

import com.founder.debateapp.dto.request.debate.DebateCreateRequest;
import com.founder.debateapp.dto.request.debate.DebatePatchRequest;
import com.founder.debateapp.dto.request.debate.DebateUpdateRequest;
import com.founder.debateapp.dto.response.debate.DebateDetailResponse;
import com.founder.debateapp.dto.response.debate.DebateListResponse;
import com.founder.debateapp.dto.response.debate.TagResponse;
import com.founder.debateapp.entity.debate.DebateFormat;
import com.founder.debateapp.entity.debate.DebateStatus;
import com.founder.debateapp.entity.debate.DebateVisibility;
import com.founder.debateapp.exception.handler.ExceptionResponse;
import com.founder.debateapp.security.UserPrincipal;
import com.founder.debateapp.service.core.debate.DebateService;
import com.founder.debateapp.service.query.DebateQueryService;
import com.founder.debateapp.service.core.tag.TagService;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/debates")
@RequiredArgsConstructor
@Tag(name = "Debate")
public class DebateController {

    private final DebateService debateService;
    private final DebateQueryService debateQueryService;
    private final TagService tagService;

    @Operation(summary = "Create a new debate", description = "Creates a new debate with the provided details. The authenticated user becomes the creator.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate created successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "One or more tags not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "TAG_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"TAG_NOT_FOUND\",\"businessErrorCode\":435,\"message\":\"Tag not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PostMapping
    public ResponseEntity<DebateDetailResponse> create(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid DebateCreateRequest request) {
        return ResponseEntity.ok(debateService.create(currentUser.id(), request));
    }

    @Operation(summary = "Full update a debate", description = "Replaces all editable fields of an existing debate. Only the creator can update.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate updated successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only the creator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "CREATOR_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CREATOR_PERMISSION_REQUIRED\",\"businessErrorCode\":405,\"message\":\"Only the creator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found or one or more tags not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "TAG_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"TAG_NOT_FOUND\",\"businessErrorCode\":435,\"message\":\"Tag not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PutMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> update(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid DebateUpdateRequest request) {
        return ResponseEntity.ok(debateService.update(id, currentUser.id(), request));
    }

    @Operation(summary = "Partial update a debate", description = "Partially updates the provided editable settings. Debate status is not updated by this endpoint. Only the creator can patch.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate patched successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Invalid request body — validation failed",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":490,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only the creator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "CREATOR_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CREATOR_PERMISSION_REQUIRED\",\"businessErrorCode\":405,\"message\":\"Only the creator can perform this action\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Debate not found or one or more tags not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(
                                            name = "DEBATE_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
                                    ),
                                    @ExampleObject(
                                            name = "TAG_NOT_FOUND",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"TAG_NOT_FOUND\",\"businessErrorCode\":435,\"message\":\"Tag not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @PatchMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> patch(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id,
            @RequestBody @Valid DebatePatchRequest request) {
        return ResponseEntity.ok(debateService.patch(id, currentUser.id(), request));
    }

    @Operation(summary = "Delete a debate", description = "Soft-deletes a debate. Only the creator can delete.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Debate deleted successfully"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Only the creator can perform this action",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "CREATOR_PERMISSION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"CREATOR_PERMISSION_REQUIRED\",\"businessErrorCode\":405,\"message\":\"Only the creator can perform this action\",\"path\":\"/api/v1/resource\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        debateService.delete(id, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List debates with filters", description = "Returns a paginated list of debates with optional filtering by status, visibility, format, tags, and search term.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated debate list returned"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @GetMapping
    public ResponseEntity<Page<DebateListResponse>> list(
            @Parameter(description = "Filter by debate status") @RequestParam(required = false) DebateStatus status,
            @Parameter(description = "Filter by visibility") @RequestParam(required = false) DebateVisibility visibility,
            @Parameter(description = "Filter by debate format") @RequestParam(required = false) DebateFormat format,
            @Parameter(description = "Filter by tags") @RequestParam(required = false) List<String> tags,
            @Parameter(description = "Search term for title/description") @RequestParam(required = false) String search,
            @Parameter(description = "Filter by creator user ID") @RequestParam(required = false) Integer creatorId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Sort fields: createdAt, scheduledAt, startedAt, title, debateId. Format: field,direction")
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.list(status, visibility, format, tags, search, creatorId,
                currentUser.id(), pageable));
    }

    @Operation(summary = "List debates a user participated in", description = "Returns a paginated list of debates where the specified user has a participant record, excluding DECLINED. JOIN_REQUESTED records are currently included.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Paginated participated debate list returned"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @GetMapping("/participated")
    public ResponseEntity<Page<DebateListResponse>> listParticipated(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "User ID to filter participated debates by", required = true) @RequestParam Integer userId,
            @Parameter(description = "Sort fields: createdAt, scheduledAt, startedAt, title, debateId")
            @PageableDefault(sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(debateQueryService.listParticipated(userId, currentUser.id(), pageable));
    }

    @Operation(summary = "Get ongoing live debates", description = "Returns debates that are currently in LIVE status from Redis cache.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Live debate list returned"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @GetMapping("/live")
    public ResponseEntity<List<DebateListResponse>> liveDebates(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Filter by debate format") @RequestParam(required = false) DebateFormat format,
            @Parameter(description = "Filter by visibility") @RequestParam(required = false) DebateVisibility visibility,
            @Parameter(description = "Filter by tags") @RequestParam(required = false) List<String> tags,
            @Parameter(description = "Search term for title/description") @RequestParam(required = false) String search) {
        return ResponseEntity.ok(debateQueryService.liveDebates(format, visibility, tags, search, currentUser.id()));
    }

    @Operation(summary = "List all tags with usage counts", description = "Returns all tags ordered by name, each with the number of debates using that tag.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Tag list returned"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @GetMapping("/tags")
    public ResponseEntity<List<TagResponse>> listTags() {
        return ResponseEntity.ok(tagService.listTags());
    }

    @Operation(summary = "Get debate detail by ID", description = "Returns full debate details including participants, votes, and session info.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate detail returned"),
            @ApiResponse(
                    responseCode = "401",
                    description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":495,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"DEBATE_NOT_FOUND\",\"businessErrorCode\":400,\"message\":\"Debate not found\",\"path\":\"/api/v1/resource\"}"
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
                                    name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":492,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}"
                            )
                    )
            )
    })
    @GetMapping("/{id}")
    public ResponseEntity<DebateDetailResponse> detail(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(description = "Debate ID", required = true) @PathVariable Integer id) {
        return ResponseEntity.ok(debateQueryService.detail(id, currentUser.id()));
    }
}
