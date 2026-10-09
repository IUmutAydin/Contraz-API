package com.founder.userservice.controller.user;

import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.user.UserService;
import com.founder.userservice.service.oauth.OAuthAccountDeletionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Users")
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;
    private final OAuthAccountDeletionService oauthAccountDeletionService;

    @Operation(summary = "Get current user details")
    @GetMapping("/user/me")
    public ResponseEntity<UserResponse> getUserInfo(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(userService.getUserInfo(currentUser.id()));
    }

    @Operation(summary = "Full update of current user")
    @PutMapping("/user/me")
    public ResponseEntity<UserResponse> updateUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(currentUser.id(), request));
    }

    @Operation(summary = "Partial update of current user")
    @PatchMapping("/user/me")
    public ResponseEntity<UserResponse> patchUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                   @Valid @RequestBody UserPatchRequest request) {
        return ResponseEntity.ok(userService.patchUser(currentUser.id(), request));
    }

    @Operation(summary = "Deactivate current account")
    @PostMapping("/user/me/deactivate")
    public ResponseEntity<Void> deactivateAccount(@AuthenticationPrincipal UserPrincipal currentUser) {
        userService.deactivate(currentUser.id());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Permanently delete current account")
    @DeleteMapping("/user/me")
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @Valid @RequestBody DeleteAccountRequest request) {
        oauthAccountDeletionService.deletePermanently(currentUser.id(), request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Request email change")
    @PostMapping("/user/me/change-email")
    public ResponseEntity<Void> changeEmail(@AuthenticationPrincipal UserPrincipal currentUser,
                                             @Valid @RequestBody EmailChangeRequest request) {
        userService.changeEmail(currentUser.id(), request);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Confirm email change")
    @PostMapping("/user/me/confirm-email")
    public ResponseEntity<Void> confirmEmailChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody EmailChangeConfirmRequest request) {
        userService.confirmEmailChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Change password")
    @PostMapping("/user/me/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Confirm password change")
    @PostMapping("/user/me/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @Valid @RequestBody PasswordChangeConfirmRequest request) {
        userService.confirmPasswordChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Ban a user")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping("/admin/moderation/users/{userId}/ban")
    public ResponseEntity<Void> banUser(
            @PathVariable Integer userId,
            @RequestParam(required = false) Long durationMs) {
        userService.banUser(userId, durationMs);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Unban a user")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @PostMapping("/admin/moderation/users/{userId}/unban")
    public ResponseEntity<Void> unbanUser(@PathVariable Integer userId) {
        userService.unbanUser(userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Grant the admin role to a user")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/users/{userId}/roles/admin")
    public ResponseEntity<Void> grantAdminRole(@PathVariable Integer userId) {
        userService.grantAdminRole(userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Grant the moderator role to a user")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/admin/users/{userId}/roles/moderator")
    public ResponseEntity<Void> grantModeratorRole(@PathVariable Integer userId) {
        userService.grantModeratorRole(userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Revoke the moderator role from a user")
    @PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
    @DeleteMapping("/admin/users/{userId}/roles/moderator")
    public ResponseEntity<Void> revokeModeratorRole(@PathVariable Integer userId) {
        userService.revokeModeratorRole(userId);
        return ResponseEntity.noContent().build();
    }
}
