package com.founder.debateapp.controller.user;

import com.founder.debateapp.dto.request.user.UserPatchRequest;
import com.founder.debateapp.dto.request.user.UserUpdateRequest;
import com.founder.debateapp.dto.response.user.UserResponse;
import com.founder.debateapp.entity.user.User;
import com.founder.debateapp.service.user.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(userService.getProfile(currentUser.getId()));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserUpdateRequest request
    ) {
        return ResponseEntity.ok(userService.updateProfile(currentUser.getId(), request));
    }

    @PatchMapping("/me")
    public ResponseEntity<UserResponse> patchProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody @Valid UserPatchRequest request
    ) {
        return ResponseEntity.ok(userService.patchProfile(currentUser.getId(), request));
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteAccount(@AuthenticationPrincipal User currentUser) {
        userService.delete(currentUser.getId());
        return ResponseEntity.noContent().build();
    }
}
