package com.founder.userservice.controller;

import com.founder.userservice.dto.request.ProfileUpdateRequest;
import com.founder.userservice.dto.response.ProfileResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Profile", description = "User profile management. All endpoints require Bearer JWT token.")
@RestController
@RequestMapping("/user/me/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @Operation(summary = "Get current user's profile", description = "Returns the authenticated user's public profile including bio, education, location, and profile picture.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
    })
    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(profileService.getProfile(currentUser.id()));
    }

    @Operation(summary = "Update profile", description = "Updates the authenticated user's profile fields: bio, education, and location. Profile picture is managed automatically via file-service upload flow.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
    })
    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(@AuthenticationPrincipal UserPrincipal currentUser,
                                                          @Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(profileService.updateProfile(currentUser.id(), request));
    }
}
