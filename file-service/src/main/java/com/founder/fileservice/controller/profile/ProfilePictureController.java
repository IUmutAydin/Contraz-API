package com.founder.fileservice.controller.profile;

import com.founder.fileservice.dto.request.profile.ProfilePictureUploadRequest;
import com.founder.fileservice.dto.response.profile.ProfilePictureConfirmResponse;
import com.founder.fileservice.dto.response.profile.ProfilePictureUploadResponse;
import com.founder.fileservice.exception.handler.ExceptionResponse;
import com.founder.fileservice.security.UserPrincipal;
import com.founder.fileservice.service.profile.ProfilePictureService;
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

import java.net.URI;

@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
@Tag(name = "Profile Pictures", description = "Profile picture upload and confirmation via S3 presigned URLs")
public class ProfilePictureController {

    private final ProfilePictureService profilePictureService;

    @Operation(summary = "Generate profile picture upload URL", description = "Creates a pending profile picture metadata entry and returns a presigned S3 upload URL.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Presigned upload URL generated successfully"),
            @ApiResponse(
                    responseCode = "400",
                    description = "Validation error in request body",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"error\":\"Bad Request\",\"code\":\"506\",\"message\":\"File name must be at most 30 characters\",\"path\":\"/files/profile-pictures\"}"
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
                    responseCode = "413",
                    description = "File size exceeds the maximum allowed size",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "FILE_TOO_LARGE",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":413,\"error\":\"Content Too Large\",\"code\":\"501\",\"message\":\"File size 15.2 MB exceeds the maximum allowed size of 5.0 MB\",\"path\":\"/files/profile-pictures\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "415",
                    description = "Unsupported file type",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "UNSUPPORTED_FILE_TYPE",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":415,\"error\":\"Unsupported Media Type\",\"code\":\"502\",\"message\":\"Unsupported file type: content-type='video/mp4', extension='mp4'\",\"path\":\"/files/profile-pictures\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected internal error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"error\":\"Internal Server Error\",\"code\":\"508\",\"message\":\"An unexpected error occurred\",\"path\":\"/files/profile-pictures\"}"
                            )
                    )
            )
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
            @ApiResponse(
                    responseCode = "400",
                    description = "Validation error in path variable",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"error\":\"Bad Request\",\"code\":\"506\",\"message\":\"confirm.fileId: must be greater than 0\",\"path\":\"/files/profile-pictures/0/confirm\"}"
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
                    description = "File ownership error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "FILE_ACCESS_DENIED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"error\":\"Forbidden\",\"code\":\"503\",\"message\":\"User 5 does not have access to file 42\",\"path\":\"/files/profile-pictures/42/confirm\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "File not found",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "FILE_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"error\":\"Not Found\",\"code\":\"500\",\"message\":\"File not found with id: 42\",\"path\":\"/files/profile-pictures/42/confirm\"}"
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "500",
                    description = "Unexpected internal error",
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(
                                    name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"error\":\"Internal Server Error\",\"code\":\"508\",\"message\":\"An unexpected error occurred\",\"path\":\"/files/profile-pictures/42/confirm\"}"
                            )
                    )
            )
    })
    @PostMapping("/profile-pictures/{fileId}/confirm")
    public ResponseEntity<ProfilePictureConfirmResponse> confirmProfilePicture(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Parameter(name = "fileId", description = "ID of the profile picture file to confirm", required = true)
            @PathVariable Integer fileId) {
        return ResponseEntity.ok(profilePictureService.confirmProfilePicture(fileId, currentUser.id()));
    }

    @DeleteMapping("/profile-pictures")
    public ResponseEntity<Void> deleteProfilePicture(@AuthenticationPrincipal UserPrincipal currentUser) {
        profilePictureService.deleteProfilePicture(currentUser.id());
        return ResponseEntity.noContent().build();
    }

}
