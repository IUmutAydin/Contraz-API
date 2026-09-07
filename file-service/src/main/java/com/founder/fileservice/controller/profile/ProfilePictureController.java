package com.founder.fileservice.controller.profile;

import com.founder.fileservice.dto.request.profile.ProfilePictureUploadRequest;
import com.founder.fileservice.dto.response.profile.ProfilePictureConfirmResponse;
import com.founder.fileservice.dto.response.profile.ProfilePictureUploadResponse;
import com.founder.fileservice.security.UserPrincipal;
import com.founder.fileservice.service.profile.ProfilePictureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
@Tag(name = "Profile Pictures")
public class ProfilePictureController {

    private final ProfilePictureService profilePictureService;

    @Operation(summary = "Generate profile picture upload URL")
    @PostMapping("/profile-pictures")
    public ResponseEntity<ProfilePictureUploadResponse> uploadProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid ProfilePictureUploadRequest request) {
        ProfilePictureUploadResponse response = profilePictureService.requestUploadUrl(
                currentUser.id(), request.fileName(), request.contentType(), request.sizeBytes());
        return ResponseEntity.created(URI.create("/files/" + response.id())).body(response);
    }

    @Operation(summary = "Confirm profile picture upload")
    @PostMapping("/profile-pictures/{fileId}/confirm")
    public ResponseEntity<ProfilePictureConfirmResponse> confirmProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the profile picture file to confirm", required = true)
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(profilePictureService.confirmProfilePicture(fileId, currentUser.id()));
    }

    @Operation(summary = "Delete profile picture")
    @DeleteMapping("/profile-pictures")
    public ResponseEntity<Void> deleteProfilePicture(@AuthenticationPrincipal UserPrincipal currentUser) {
        profilePictureService.deleteProfilePicture(currentUser.id());
        return ResponseEntity.noContent().build();
    }

}
