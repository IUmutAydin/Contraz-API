package com.founder.userservice.controller.user;

import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.exception.handler.ExceptionResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.user.UserService;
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

@Tag(name = "User", description = "Authenticated user account management. All endpoints require Bearer JWT token.")
@RestController
@RequestMapping("/user/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Get current user details", description = "Returns the authenticated user's profile information including name, email, username, and account status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User details retrieved successfully"),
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
    @GetMapping
    public ResponseEntity<UserResponse> getUserInfo(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(userService.getUserInfo(currentUser.id()));
    }

    @Operation(summary = "Full update of current user", description = "Replaces all mutable fields of the authenticated user. All provided fields are validated.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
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
    @PutMapping
    public ResponseEntity<UserResponse> updateUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(currentUser.id(), request));
    }

    @Operation(summary = "Partial update of current user", description = "Updates only the provided fields of the authenticated user. Omitted fields remain unchanged.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User patched successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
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
    @PatchMapping
    public ResponseEntity<UserResponse> patchUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                   @Valid @RequestBody UserPatchRequest request) {
        return ResponseEntity.ok(userService.patchUser(currentUser.id(), request));
    }

    @Operation(summary = "Delete account", description = "Deletes the authenticated user's account. Supports both soft and permanent deletion.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Account deleted successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error or incorrect password for permanent delete",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"),
                                    @ExampleObject(name = "INCORRECT_PASSWORD",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"INCORRECT_PASSWORD\",\"businessErrorCode\":304,\"message\":\"Current password is incorrect\",\"path\":\"/api/v1/resource\"}")
                            })),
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
    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @RequestParam(defaultValue = "false") boolean permanent,
                                               @Valid @RequestBody DeleteAccountRequest request) {
        if (permanent) {
            userService.deletePermanently(currentUser.id(), request.password());
        } else {
            userService.delete(currentUser.id());
        }
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Request email change", description = "Initiates an email change request by sending a verification token to the new email address.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Email change verification sent"),
            @ApiResponse(responseCode = "400", description = "Validation error or incorrect password",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"),
                                    @ExampleObject(name = "INCORRECT_PASSWORD",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"INCORRECT_PASSWORD\",\"businessErrorCode\":304,\"message\":\"Current password is incorrect\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":395,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "404", description = "User not found",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"USER_NOT_FOUND\",\"businessErrorCode\":310,\"message\":\"User not found\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "409", description = "New email is already taken by another user",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_ALREADY_EXISTS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"USER_ALREADY_EXISTS\",\"businessErrorCode\":311,\"message\":\"User already exists\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_FAILED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"EMAIL_SEND_FAILED\",\"businessErrorCode\":340,\"message\":\"Failed to send email\",\"path\":\"/api/v1/resource\"}")))
    })
    @PostMapping("/change-email")
    public ResponseEntity<Void> changeEmail(@AuthenticationPrincipal UserPrincipal currentUser,
                                             @Valid @RequestBody EmailChangeRequest request) {
        userService.changeEmail(currentUser.id(), request);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Confirm email change", description = "Confirms the email change by validating the token sent to the new email address.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Email changed successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error or invalid confirmation token",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"),
                                    @ExampleObject(name = "VERIFICATION_TOKEN_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VERIFICATION_TOKEN_INVALID\",\"businessErrorCode\":301,\"message\":\"Verification token is invalid\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":395,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
    })
    @PostMapping("/confirm-email")
    public ResponseEntity<Void> confirmEmailChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody EmailChangeConfirmRequest request) {
        userService.confirmEmailChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Change password", description = "Initiates a password change by sending a confirmation token after validating the current password.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password change verification sent"),
            @ApiResponse(responseCode = "400", description = "Current password is incorrect or validation error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"),
                                    @ExampleObject(name = "INCORRECT_PASSWORD",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"INCORRECT_PASSWORD\",\"businessErrorCode\":304,\"message\":\"Current password is incorrect\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":395,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_FAILED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"EMAIL_SEND_FAILED\",\"businessErrorCode\":340,\"message\":\"Failed to send email\",\"path\":\"/api/v1/resource\"}")))
    })
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Confirm password change", description = "Confirms the password change by validating the confirmation token and setting the new password.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password changed successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error or invalid confirmation token",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"),
                                    @ExampleObject(name = "VERIFICATION_TOKEN_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VERIFICATION_TOKEN_INVALID\",\"businessErrorCode\":301,\"message\":\"Verification token is invalid\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid gateway headers",
                    content = @Content(mediaType = "application/json",
                            examples = @ExampleObject(name = "AUTHENTICATION_REQUIRED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"AUTHENTICATION_REQUIRED\",\"businessErrorCode\":395,\"message\":\"Authentication is required\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
    })
    @PostMapping("/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @Valid @RequestBody PasswordChangeConfirmRequest request) {
        userService.confirmPasswordChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }
}
