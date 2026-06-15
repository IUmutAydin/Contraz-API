package com.founder.userservice.controller;

import com.founder.userservice.dto.response.ProfileResponse;
import com.founder.userservice.service.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "User Profile", description = "Public profile lookup by user identifier. Requires Bearer JWT token.")
@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserProfileController {

    private final ProfileService profileService;

    @Operation(summary = "Get public profile by user id",
            description = "Returns the public profile of any user by id, including username, name, bio, education, location, and profile picture. Email is never exposed.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Public profile retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token"),
            @ApiResponse(responseCode = "404", description = "User not found")
    })
    @GetMapping("/{id}/profile")
    public ResponseEntity<ProfileResponse> getPublicProfile(@PathVariable Integer id) {
        return ResponseEntity.ok(profileService.getPublicProfile(id));
    }
}
