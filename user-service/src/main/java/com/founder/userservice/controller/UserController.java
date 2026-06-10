package com.founder.userservice.controller;

import com.founder.userservice.dto.request.*;
import com.founder.userservice.dto.response.UserResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.UserService;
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

@Tag(name = "User", description = "Authenticated user account management. All endpoints require Bearer JWT token.")
@RestController
@RequestMapping("/user/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Get current user details", description = "Returns the authenticated user's profile information including name, email, username, and account status.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User details retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
    })
    @GetMapping
    public ResponseEntity<UserResponse> getUserInfo(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(userService.getUserInfo(currentUser.id()));
    }

    @Operation(summary = "Full update of current user", description = "Replaces all mutable fields of the authenticated user. All provided fields are validated.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User updated successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
    })
    @PutMapping
    public ResponseEntity<UserResponse> updateUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(currentUser.id(), request));
    }

    @Operation(summary = "Partial update of current user", description = "Updates only the provided fields of the authenticated user. Omitted fields remain unchanged.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User patched successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
    })
    @PatchMapping
    public ResponseEntity<UserResponse> patchUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                   @Valid @RequestBody UserPatchRequest request) {
        return ResponseEntity.ok(userService.patchUser(currentUser.id(), request));
    }

    @Operation(summary = "Delete account", description = "Deletes the authenticated user's account. Supports both soft and permanent deletion.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Account deleted successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error or incorrect password for permanent delete"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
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
            @ApiResponse(responseCode = "400", description = "Validation error or incorrect password"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token"),
            @ApiResponse(responseCode = "409", description = "New email is already taken by another user")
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
            @ApiResponse(responseCode = "400", description = "Invalid or expired confirmation token"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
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
            @ApiResponse(responseCode = "400", description = "Current password is incorrect or validation error"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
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
            @ApiResponse(responseCode = "400", description = "Invalid or expired confirmation token"),
            @ApiResponse(responseCode = "401", description = "Unauthorized — missing or invalid JWT token")
    })
    @PostMapping("/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @Valid @RequestBody PasswordChangeConfirmRequest request) {
        userService.confirmPasswordChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }
}
