package com.founder.userservice.controller;

import com.founder.userservice.dto.request.*;
import com.founder.userservice.dto.response.UserResponse;
import com.founder.userservice.security.UserPrincipal;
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
    public ResponseEntity<UserResponse> getUserInfo(@AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(userService.getUserInfo(currentUser.id()));
    }

    @PutMapping
    public ResponseEntity<UserResponse> updateUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(currentUser.id(), request));
    }

    @PatchMapping
    public ResponseEntity<UserResponse> patchUser(@AuthenticationPrincipal UserPrincipal currentUser,
                                                   @Valid @RequestBody UserPatchRequest request) {
        return ResponseEntity.ok(userService.patchUser(currentUser.id(), request));
    }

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

    @PostMapping("/change-email")
    public ResponseEntity<Void> changeEmail(@AuthenticationPrincipal UserPrincipal currentUser,
                                             @Valid @RequestBody EmailChangeRequest request) {
        userService.changeEmail(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/confirm-email")
    public ResponseEntity<Void> confirmEmailChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                    @Valid @RequestBody EmailChangeConfirmRequest request) {
        userService.confirmEmailChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/change-password")
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal UserPrincipal currentUser,
                                                @Valid @RequestBody PasswordChangeRequest request) {
        userService.changePassword(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/confirm-password")
    public ResponseEntity<Void> confirmPasswordChange(@AuthenticationPrincipal UserPrincipal currentUser,
                                                       @Valid @RequestBody PasswordChangeConfirmRequest request) {
        userService.confirmPasswordChange(currentUser.id(), request);
        return ResponseEntity.ok().build();
    }
}
