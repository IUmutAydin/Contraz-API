package com.founder.debateapp.controller.user;

import com.founder.debateapp.dto.request.user.*;
import com.founder.debateapp.dto.response.user.UserProfileResponse;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.user.TokenType;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.core.auth.AuthenticationService;
import com.founder.debateapp.service.core.user.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.mail.MessagingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
@Tag(name = "User")
public class UserController {

    private final UserService userService;
    private final AuthenticationService authService;

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userService.getUser(currentUser.getId()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserUpdateRequest request
    ) {
        return ResponseEntity.ok(userService.updateUser(currentUser.getId(), request));
    }

    @PatchMapping("/me")
    public ResponseEntity<UserResponse> patchProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserPatchRequest request
    ) {
        return ResponseEntity.ok(userService.patchUser(currentUser.getId(), request));
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteAccount(
            @AuthenticationPrincipal User currentUser,
            @RequestParam(defaultValue = "false") boolean permanent,
            @RequestBody @Valid DeleteAccountRequest request
    ) {
        if (permanent) {
            userService.deletePermanently(currentUser.getId(), request.password());
        } else {
            userService.delete(currentUser.getId());
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/me/change-email")
    public ResponseEntity<Void> requestEmailChange(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid EmailChangeRequest request
    ) throws MessagingException {
        authService.requestEmailChange(currentUser.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/me/confirm-email")
    public ResponseEntity<UserResponse> confirmEmailChange(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid EmailChangeConfirmRequest request
    ) {
        return ResponseEntity.ok(authService.confirmEmailChange(currentUser.getId(), request));
    }

    @PostMapping("/me/change-password")
    public ResponseEntity<Void> requestPasswordChange(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid PasswordChangeRequest request
    ) throws MessagingException {
        authService.requestPasswordChange(currentUser.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/me/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid PasswordChangeConfirmRequest request
    ) {
        authService.confirmPasswordChange(currentUser.getId(), request);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/me/profile")
    public ResponseEntity<UserProfileResponse> getUserProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userService.getProfile(currentUser.getId()));
    }

    @PutMapping("/me/profile")
    public ResponseEntity<UserProfileResponse> updateUserProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserProfileUpdateRequest request
    ) {
        return ResponseEntity.ok(userService.updateProfile(currentUser.getId(), request));
    }

    @PatchMapping("/me/profile")
    public ResponseEntity<UserProfileResponse> patchUserProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserProfilePatchRequest request
    ) {
        return ResponseEntity.ok(userService.patchProfile(currentUser.getId(), request));
    }
}
