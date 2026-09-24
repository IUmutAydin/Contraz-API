package com.founder.userservice.controller.profile;

import com.founder.userservice.dto.request.moderation.ModerationReportRequest;
import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.dto.response.moderation.ModerationReportAcceptedResponse;
import com.founder.userservice.dto.response.user.UserSearchResponse;
import com.founder.userservice.service.profile.ProfileService;
import com.founder.userservice.service.user.UserService;
import com.founder.userservice.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@Tag(name = "Profiles")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserProfileController {

    private final ProfileService profileService;
    private final UserService userService;

    @Operation(summary = "Search active users")
    @GetMapping("/search")
    public ResponseEntity<Page<UserSearchResponse>> searchUsers(
            @Parameter(description = "Username or name search query") @RequestParam(defaultValue = "")
            @NotBlank(message = "Query must not be blank")
            @Size(min = 2, max = 50, message = "Query must be between 2 and 50 characters")
            String query,
            @ParameterObject @PageableDefault(size = 20, sort = "userName") Pageable pageable) {
        return ResponseEntity.ok(userService.searchUsers(query, pageable));
    }

    @Operation(summary = "Get public profile by user id")
    @GetMapping("/{id}/profile")
    public ResponseEntity<ProfileResponse> getPublicProfile(
                                                             @Parameter(description = "User identifier", required = true) @PathVariable Integer id,
                                                             @AuthenticationPrincipal UserPrincipal currentUser,
                                                             @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return ResponseEntity.ok(profileService.getPublicProfile(id, currentUser.id(), pageable));
    }

    @Operation(summary = "Report a user profile")
    @PostMapping("/{id}/profile/reports")
    public ResponseEntity<ModerationReportAcceptedResponse> reportProfile(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(profileService.report(currentUser.id(), id, request));
    }

    @Operation(summary = "Report a profile picture")
    @PostMapping("/{id}/profile-picture/reports")
    public ResponseEntity<ModerationReportAcceptedResponse> reportProfilePicture(
            @PathVariable Integer id,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ModerationReportRequest request) {
        return ResponseEntity.accepted()
                .body(profileService.reportProfilePicture(currentUser.id(), id, request));
    }

}
