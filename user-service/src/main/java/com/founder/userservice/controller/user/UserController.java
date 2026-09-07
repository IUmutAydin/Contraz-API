package com.founder.userservice.controller.user;

import com.founder.userservice.dto.request.user.*;
import com.founder.userservice.dto.response.user.UserResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Users")
@RestController
@RequestMapping("/user/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "Get current user details")
    @GetMapping
    public ResponseEntity<UserResponse> getUserInfo(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(userService.getUserInfo(currentUser.id()));
    }

    @Operation(summary = "Full update of current user")
    @PutMapping
    public ResponseEntity<UserResponse> updateUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(currentUser.id(), request));
    }

    @Operation(summary = "Partial update of current user")
    @PatchMapping
    public ResponseEntity<UserResponse> patchUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                   @Valid @RequestBody UserPatchRequest request) {
        return ResponseEntity.ok(userService.patchUser(currentUser.id(), request));
    }

    @Operation(summary = "Delete account")
    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal UserPrincipal currentUser,
                                               @Parameter(description = "Whether to permanently delete the account")
                                               @RequestParam(defaultValue = "false") boolean permanent,
                                               @Valid @RequestBody DeleteAccountRequest request) {
        if (permanent) {
            userService.deletePermanently(currentUser.id(), request.password());
        } else {
            userService.delete(currentUser.id());
        }
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Request email change")
    @PostMapping("/change-email")
    public ResponseEntity<Void> changeEmail(@AuthenticationPrincipal UserPrincipal currentUser,
                                             @Valid @RequestBody EmailChangeRequest request) {
        userService.changeEmail(currentUser.id(), request);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Confirm email change")
    @PostMapping("/confirm-email")
    public ResponseEntity<Void> confirmEmailChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody EmailChangeConfirmRequest request) {
        userService.confirmEmailChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Change password")
    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Confirm password change")
    @PostMapping("/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @Valid @RequestBody PasswordChangeConfirmRequest request) {
        userService.confirmPasswordChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }
}
