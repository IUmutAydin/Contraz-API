package com.founder.userservice.controller.profile;

import com.founder.userservice.dto.request.profile.ProfileUpdateRequest;
import com.founder.userservice.dto.response.profile.ProfileResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.profile.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Profiles")
@RestController
@RequestMapping("/user/me/profile")
@RequiredArgsConstructor
public class ProfileController {

    private final ProfileService profileService;

    @Operation(summary = "Get current user's profile")
    @GetMapping
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(profileService.getProfile(currentUser.id()));
    }

    @Operation(summary = "Update profile")
    @PutMapping
    public ResponseEntity<ProfileResponse> updateProfile(@AuthenticationPrincipal UserPrincipal currentUser,
                                                          @Valid @RequestBody ProfileUpdateRequest request) {
        return ResponseEntity.ok(profileService.updateProfile(currentUser.id(), request));
    }
}
