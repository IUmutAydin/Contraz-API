package com.founder.userservice.controller;

import com.founder.userservice.dto.request.AuthenticationRequest;
import com.founder.userservice.dto.request.ForgotPasswordRequest;
import com.founder.userservice.dto.request.PasswordResetRequest;
import com.founder.userservice.dto.request.RefreshTokenRequest;
import com.founder.userservice.dto.request.RegistrationRequest;
import com.founder.userservice.dto.response.AuthenticationResponse;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.AuthenticationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.mail.MessagingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication", description = "User registration, login, token management, and account activation")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final UserRepository userRepository;

    @Operation(summary = "Register a new user", description = "Creates a new user account and sends an activation email. The account must be activated before login.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Registration accepted, activation email sent"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body"),
            @ApiResponse(responseCode = "409", description = "User with given email or username already exists")
    })
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<Void> register(@Valid @RequestBody RegistrationRequest request) throws MessagingException {
        authenticationService.register(request);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Check username availability", description = "Returns true if the username is available (not taken by any existing user).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Availability check result returned"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid username parameter")
    })
    @GetMapping("/check-username")
    public ResponseEntity<Boolean> checkUsername(
            @Parameter(name = "username", description = "Username to check for availability", required = true)
            @RequestParam String username) {
        return ResponseEntity.ok(!userRepository.existsByUserName(username));
    }

    @Operation(summary = "Authenticate user", description = "Logs in a user with email and password. Returns a JWT access token and a refresh token. Account must be activated.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authentication successful, tokens returned"),
            @ApiResponse(responseCode = "401", description = "Invalid email or password"),
            @ApiResponse(responseCode = "403", description = "Account not activated or locked")
    })
    @PostMapping("/authenticate")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<AuthenticationResponse> authenticate(@Valid @RequestBody AuthenticationRequest request) {
        return ResponseEntity.ok(authenticationService.authenticate(request));
    }

    @Operation(summary = "Refresh JWT token", description = "Exchanges a valid refresh token for a new access token and refresh token pair. The old refresh token is revoked.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token refreshed successfully"),
            @ApiResponse(responseCode = "401", description = "Invalid or expired refresh token")
    })
    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<AuthenticationResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authenticationService.refreshToken(request.refreshToken()));
    }

    @Operation(summary = "Logout user", description = "Revokes the given refresh token, effectively ending the session. Access tokens expire naturally.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Logged out successfully, refresh token revoked")
    })
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authenticationService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Activate account", description = "Activates a newly registered account using the token sent to the user's email address.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Account activated successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid or expired activation token")
    })
    @GetMapping("/activate-account")
    public ResponseEntity<Void> activateAccount(
            @Parameter(name = "token", description = "Activation token received via email", required = true)
            @RequestParam String token,
            @Parameter(name = "email", description = "Email address of the account to activate", required = true)
            @RequestParam String email) {
        authenticationService.activate(token, email);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Resend activation email", description = "Sends a new activation email to the specified address if the account exists and is not yet activated.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Activation email resent"),
            @ApiResponse(responseCode = "404", description = "No user found with the given email"),
            @ApiResponse(responseCode = "409", description = "Account is already activated")
    })
    @PostMapping("/resend-activation")
    public ResponseEntity<Void> resendActivation(
            @Parameter(name = "email", description = "Email address to resend activation to", required = true)
            @RequestParam String email) throws MessagingException {
        authenticationService.resendActivation(email);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Request password reset", description = "Sends a password reset code to the specified email address if an account exists with that email. Always returns 202 to prevent email enumeration.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "If email exists, reset code sent; if not, silently accepted")
    })
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) throws MessagingException {
        authenticationService.forgotPassword(request.email());
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Reset password", description = "Resets the user's password using the token received via email.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password reset successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid or expired reset token")
    })
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        authenticationService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
