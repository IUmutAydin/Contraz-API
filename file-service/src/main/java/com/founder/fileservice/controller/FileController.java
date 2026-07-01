package com.founder.fileservice.controller;

import com.founder.fileservice.dto.request.DebateFileUploadRequest;
import com.founder.fileservice.dto.request.ProfilePictureUploadRequest;
import com.founder.fileservice.dto.response.DebateFileResponse;
import com.founder.fileservice.dto.response.ProfilePictureResponse;
import com.founder.fileservice.security.UserPrincipal;
import com.founder.fileservice.service.DebateFileService;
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
import java.util.List;

@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
@Tag(name = "Files")
public class FileController {

    private final DebateFileService debateFileService;
    private final ProfilePictureService profilePictureService;

    /*
    @Operation(summary = "Generate debate file upload URL", description = "Creates a pending file metadata entry and returns a presigned S3 upload URL. The user must be an accepted participant of the debate.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Presigned upload URL generated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers")
    })
    @PostMapping("/debates")
    public ResponseEntity<DebateFileResponse> uploadDebateFile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid DebateFileUploadRequest request) {
        DebateFileResponse response = debateFileService.requestDebateFileUploadUrl(
                request.debateId(), currentUser.id(),
                request.fileName(), request.contentType(), request.sizeBytes());
        return ResponseEntity.created(URI.create("/files/" + response.id())).body(response);
    }
    */

    @Operation(summary = "Generate profile picture upload URL", description = "Creates a pending profile picture metadata entry and returns a presigned S3 upload URL.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Presigned upload URL generated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers")
    })
    @PostMapping("/profile-pictures")
    public ResponseEntity<ProfilePictureResponse> uploadProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody @Valid ProfilePictureUploadRequest request) {
        ProfilePictureResponse response = profilePictureService.requestUploadUrl(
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
    public ResponseEntity<ProfilePictureResponse> confirmProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the profile picture file to confirm", required = true)
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(profilePictureService.confirmProfilePicture(fileId, currentUser.id()));
    }

    @Operation(summary = "Delete profile picture", description = "Soft-deletes the authenticated user's profile picture. Only the owner can delete their own profile picture.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Profile picture deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(responseCode = "403", description = "Forbidden — user does not own this file"),
            @ApiResponse(responseCode = "404", description = "File not found")
    })
    @DeleteMapping("/profile-pictures/{fileId}")
    public ResponseEntity<Void> deleteProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the profile picture to delete", required = true)
            @PathVariable Integer fileId) {
        profilePictureService.delete(fileId, currentUser.id());
        return ResponseEntity.noContent().build();
    }

    /*
    @Operation(summary = "Delete debate file", description = "Soft-deletes a debate file. Only the file owner can delete. Publishes a file deletion event via outbox.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Debate file deleted successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(responseCode = "403", description = "Forbidden — user does not own this file"),
            @ApiResponse(responseCode = "404", description = "File not found")
    })
    @DeleteMapping("/debates/{fileId}")
    public ResponseEntity<Void> deleteDebateFile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the debate file to delete", required = true)
            @PathVariable Integer fileId) {
        debateFileService.delete(fileId, currentUser.id());
        return ResponseEntity.noContent().build();
    }
    */

    /*
    @Operation(summary = "List debate files", description = "Returns all completed files for a specific debate. The user must be an accepted participant.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "List of debate files returned successfully")
    })
    @GetMapping("/debates/debate/{debateId}")
    public ResponseEntity<List<DebateFileResponse>> listDebateFiles(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "debateId", description = "ID of the debate to list files for", required = true)
            @PathVariable Integer debateId) {
        return ResponseEntity.ok(debateFileService.listDebateFiles(debateId, currentUser.id()));
    }
    */

    /*
    @Operation(summary = "Confirm debate file upload", description = "Confirms that the debate file has been uploaded to S3. Verifies file existence via S3 HEAD request and publishes a file uploaded event via outbox.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Debate file confirmed successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers"),
            @ApiResponse(responseCode = "404", description = "File not found or not owned by the user")
    })
    @PostMapping("/debates/{fileId}/confirm")
    public ResponseEntity<DebateFileResponse> confirmDebateFile(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the debate file to confirm", required = true)
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(debateFileService.confirmDebateFile(fileId, currentUser.id()));
    }
    */
}
