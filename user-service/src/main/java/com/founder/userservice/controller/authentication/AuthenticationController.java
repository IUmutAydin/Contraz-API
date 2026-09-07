package com.founder.userservice.controller.authentication;

import com.founder.userservice.dto.request.authentication.AuthenticationRequest;
import com.founder.userservice.dto.request.authentication.ForgotPasswordRequest;
import com.founder.userservice.dto.request.authentication.PasswordResetRequest;
import com.founder.userservice.dto.request.authentication.RefreshTokenRequest;
import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.service.authentication.AuthenticationService;
import com.founder.userservice.service.user.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final UserService userService;

    @Operation(summary = "Register a new user")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<Void> register(@Valid @RequestBody RegistrationRequest request) {
        authenticationService.register(request);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Check username availability")
    @GetMapping("/check-username")
    public ResponseEntity<Boolean> checkUsername(
            @Parameter(name = "username", description = "Username to check for availability", required = true)
            @RequestParam String username) {
        return ResponseEntity.ok(userService.isUsernameAvailable(username));
    }

    @Operation(summary = "Authenticate user")
    @PostMapping("/authenticate")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<AuthenticationResponse> authenticate(@Valid @RequestBody AuthenticationRequest request) {
        return ResponseEntity.ok(authenticationService.authenticate(request));
    }

    @Operation(summary = "Refresh JWT token")
    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<AuthenticationResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authenticationService.refreshToken(request.refreshToken()));
    }

    @Operation(summary = "Logout user")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authenticationService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Activate account")
    @GetMapping("/activate-account")
    public ResponseEntity<Void> activateAccount(
            @Parameter(name = "token", description = "Activation token received via email", required = true)
            @RequestParam String token,
            @Parameter(name = "email", description = "Email address of the account to activate", required = true)
            @RequestParam String email) {
        authenticationService.activate(token, email);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Resend activation email")
    @PostMapping("/resend-activation")
    public ResponseEntity<Void> resendActivation(
            @Parameter(name = "email", description = "Email address to resend activation to", required = true)
            @RequestParam String email) {
        authenticationService.resendActivation(email);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Request password reset")
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authenticationService.forgotPassword(request.email());
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Reset password")
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        authenticationService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
