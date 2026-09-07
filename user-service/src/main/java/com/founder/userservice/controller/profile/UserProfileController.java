package com.founder.userservice.controller.profile;

import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.exception.handler.ExceptionResponse;
import com.founder.userservice.service.profile.ProfileService;
import com.founder.userservice.service.user.UserService;
import com.founder.userservice.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@Tag(name = "User Profile", description = "Public profile lookup by user identifier. Requires Bearer JWT token.")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserProfileController {

    private final ProfileService profileService;
    private final UserService userService;

    @Operation(summary = "Search active users",
            description = "Searches active public users by username, first name, last name, or full name. Email is never exposed.")
    @GetMapping("/search")
    public ResponseEntity<Page<UserSearchResponse>> searchUsers(
            @RequestParam(defaultValue = "")
            @NotBlank(message = "Query must not be blank")
            @Size(min = 2, max = 50, message = "Query must be between 2 and 50 characters")
            String query,
            @ParameterObject @PageableDefault(size = 20, sort = "userName") Pageable pageable) {
        return ResponseEntity.ok(userService.searchUsers(query, pageable));
    }

    @Operation(summary = "Get public profile by user id",
            description = "Returns the public profile of any user by id with paginated followers and following lists. If the profile owner has blocked the requester, only generic identity fields and the profile picture are returned; social lists are omitted. Email is never exposed.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Public profile retrieved successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in path parameter",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"))),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":395,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"USER_NOT_FOUND\",\"businessErrorCode\":310,\"message\":\"User not found\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
    })
    @GetMapping("/{id}/profile")
    public ResponseEntity<ProfileResponse> getPublicProfile(@PathVariable Integer id,
                                                             @AuthenticationPrincipal UserPrincipal currentUser,
                                                             @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(profileService.getPublicProfile(id, currentUser.id(), pageable));
    }
}
