package com.founder.fileservice.controller;

import com.founder.fileservice.dto.request.ProfilePictureUploadRequest;
import com.founder.fileservice.dto.response.ProfilePictureConfirmResponse;
import com.founder.fileservice.dto.response.ProfilePictureUploadResponse;
import com.founder.fileservice.security.UserPrincipal;
import com.founder.fileservice.service.ProfilePictureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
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
@Tag(name = "Profile Pictures", description = "Profile picture upload and confirmation via S3 presigned URLs")
public class FileController {

    private final ProfilePictureService profilePictureService;

    @Operation(summary = "Generate profile picture upload URL", description = "Creates a pending profile picture metadata entry and returns a presigned S3 upload URL.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Presigned upload URL generated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers")
    })
    @PostMapping("/profile-pictures")
    public ResponseEntity<ProfilePictureUploadResponse> uploadProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid ProfilePictureUploadRequest request) {
        ProfilePictureUploadResponse response = profilePictureService.requestUploadUrl(
                currentUser.id(), request.fileName(), request.contentType(), request.sizeBytes());
        return ResponseEntity.created(URI.create("/files/" + response.id())).body(response);
    }

    @Operation(summary = "Confirm profile picture upload", description = "Confirms that the profile picture has been uploaded to S3. Verifies file existence via S3 HEAD request.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Profile picture confirmed successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(responseCode = "404", description = "File not found or not owned by the user")
    })
    @PostMapping("/profile-pictures/{fileId}/confirm")
    public ResponseEntity<ProfilePictureConfirmResponse> confirmProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the profile picture file to confirm", required = true)
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(profilePictureService.confirmProfilePicture(fileId, currentUser.id()));
    }
}
