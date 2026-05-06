package com.founder.userservice.controller;

import com.founder.userservice.dto.request.*;
import com.founder.userservice.dto.response.UserResponse;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/user/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public ResponseEntity<UserResponse> getUserInfo(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userService.getUserInfo(currentUser.getId()));
    }

    @PutMapping
    public ResponseEntity<UserResponse> updateUser(@AuthenticationPrincipal User currentUser,
                                                    @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(currentUser.getId(), request));
    }

    @PatchMapping
    public ResponseEntity<UserResponse> patchUser(@AuthenticationPrincipal User currentUser,
                                                   @Valid @RequestBody UserPatchRequest request) {
        return ResponseEntity.ok(userService.patchUser(currentUser.getId(), request));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal User currentUser,
                                               @Valid @RequestBody DeleteAccountRequest request) {
        userService.deleteAccount(currentUser.getId(), request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/change-email")
    public ResponseEntity<Void> changeEmail(@AuthenticationPrincipal User currentUser,
                                             @Valid @RequestBody EmailChangeRequest request) {
        userService.changeEmail(currentUser.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/confirm-email")
    public ResponseEntity<Void> confirmEmailChange(@Valid @RequestBody EmailChangeConfirmRequest request) {
        userService.confirmEmailChange(request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal User currentUser,
                                                @Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(currentUser.getId(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(@Valid @RequestBody PasswordChangeConfirmRequest request) {
        userService.confirmPasswordChange(request);
        return ResponseEntity.ok().build();
    }
}
