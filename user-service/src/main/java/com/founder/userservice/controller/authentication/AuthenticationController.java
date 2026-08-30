package com.founder.userservice.controller.authentication;

import com.founder.userservice.dto.request.authentication.AuthenticationRequest;
import com.founder.userservice.dto.request.authentication.ForgotPasswordRequest;
import com.founder.userservice.dto.request.authentication.PasswordResetRequest;
import com.founder.userservice.dto.request.authentication.RefreshTokenRequest;
import com.founder.userservice.dto.request.authentication.RegistrationRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.exception.handler.ExceptionResponse;
import com.founder.userservice.service.authentication.AuthenticationService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Authentication", description = "User registration, login, token management, and account activation")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final UserService userService;

    @Operation(summary = "Register a new user", description = "Creates a new user account and sends an activation email. The account must be activated before login.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Registration accepted, activation email sent"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Email must be valid\",\"Password must be at least 8 characters\"]}"))),
            @ApiResponse(responseCode = "409", description = "User with given email or username already exists",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_ALREADY_EXISTS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":303,\"businessErrorDescription\":\"User already exists\",\"error\":\"User already exists with email: foo@bar.com\"}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Failed to send email, please try again\",\"error\":\"Failed to connect to email server\"}")))
    })
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ResponseEntity<Void> register(@Valid @RequestBody RegistrationRequest request) {
        authenticationService.register(request);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Check username availability", description = "Returns true if the username is available (not taken by any existing user).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Availability check result returned"),
            @ApiResponse(responseCode = "400", description = "Missing or invalid username parameter",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Username must be between 3 and 30 characters\"]}")))
    })
    @GetMapping("/check-username")
    public ResponseEntity<Boolean> checkUsername(
            @Parameter(name = "username", description = "Username to check for availability", required = true)
            @RequestParam String username) {
        return ResponseEntity.ok(userService.isUsernameAvailable(username));
    }

    @Operation(summary = "Authenticate user", description = "Logs in a user with email and password. Returns a JWT access token and a refresh token. Account must be activated.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authentication successful, tokens returned"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Email must be valid\",\"Password must be at least 8 characters\"]}"))),
            @ApiResponse(responseCode = "401", description = "Invalid email or password",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "BAD_CREDENTIALS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":300,\"businessErrorDescription\":\"Login and / or Password is incorrect\",\"error\":\"Bad credentials\"}"))),
            @ApiResponse(responseCode = "403", description = "Account disabled or locked",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "ACCOUNT_DISABLED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":308,\"businessErrorDescription\":\"Account is disabled\",\"error\":\"User is disabled\"}"),
                                    @ExampleObject(name = "ACCOUNT_LOCKED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":309,\"businessErrorDescription\":\"Account is locked\",\"error\":\"User account is locked\"}")
                            })),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}")))
    })
    @PostMapping("/authenticate")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<AuthenticationResponse> authenticate(@Valid @RequestBody AuthenticationRequest request) {
        return ResponseEntity.ok(authenticationService.authenticate(request));
    }

    @Operation(summary = "Refresh JWT token", description = "Exchanges a valid refresh token for a new access token and refresh token pair. The old refresh token is revoked.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Token refreshed successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Refresh token must not be blank\"]}"))),
            @ApiResponse(responseCode = "401", description = "Invalid or expired refresh token",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "REFRESH_TOKEN_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":307,\"businessErrorDescription\":\"Refresh token is invalid or expired\",\"error\":\"Refresh token is invalid or expired\"}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}")))
    })
    @PostMapping("/refresh")
    @ResponseStatus(HttpStatus.OK)
    public ResponseEntity<AuthenticationResponse> refreshToken(@Valid @RequestBody RefreshTokenRequest request) {
        return ResponseEntity.ok(authenticationService.refreshToken(request.refreshToken()));
    }

    @Operation(summary = "Logout user", description = "Revokes the given refresh token, effectively ending the session. Access tokens expire naturally.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Logged out successfully, refresh token revoked"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Refresh token must not be blank\"]}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}")))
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
            @ApiResponse(responseCode = "400", description = "Invalid or expired activation token, or account already activated",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "ACTIVATION_TOKEN_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":301,\"businessErrorDescription\":\"Activation token is invalid\",\"error\":\"Activation token is invalid or expired\"}"),
                                    @ExampleObject(name = "ACCOUNT_ALREADY_ACTIVATED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":304,\"businessErrorDescription\":\"Account is already activated\",\"error\":\"Account is already activated\"}")
                            })),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}")))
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
            @ApiResponse(responseCode = "400", description = "Account is already activated",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "ACCOUNT_ALREADY_ACTIVATED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":304,\"businessErrorDescription\":\"Account is already activated\",\"error\":\"Account is already activated\"}"))),
            @ApiResponse(responseCode = "404", description = "No user found with the given email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":302,\"businessErrorDescription\":\"User not found\",\"error\":\"User not found with email: foo@bar.com\"}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Failed to send email, please try again\",\"error\":\"Failed to connect to email server\"}")))
    })
    @PostMapping("/resend-activation")
    public ResponseEntity<Void> resendActivation(
            @Parameter(name = "email", description = "Email address to resend activation to", required = true)
            @RequestParam String email) {
        authenticationService.resendActivation(email);
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Request password reset", description = "Sends a password reset code to the specified email address if an account exists with that email. Always returns 202 to prevent email enumeration.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "If email exists, reset code sent; if not, silently accepted"),
            @ApiResponse(responseCode = "400", description = "Validation error in request body",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "VALIDATION_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Email must be valid\"]}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Failed to send email, please try again\",\"error\":\"Failed to connect to email server\"}")))
    })
    @PostMapping("/forgot-password")
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        authenticationService.forgotPassword(request.email());
        return ResponseEntity.accepted().build();
    }

    @Operation(summary = "Reset password", description = "Resets the user's password using the token received via email.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Password reset successfully"),
            @ApiResponse(responseCode = "400", description = "Validation error or invalid reset token",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "VALIDATION_ERROR",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"validationErrors\":[\"Password must be at least 8 characters\"]}"),
                                    @ExampleObject(name = "ACTIVATION_TOKEN_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorCode\":301,\"businessErrorDescription\":\"Activation token is invalid\",\"error\":\"Activation token is invalid or expired\"}")
                            })),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "INTERNAL_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"businessErrorDescription\":\"Internal error, please contact the admin\",\"error\":\"Unexpected error occurred\"}")))
    })
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        authenticationService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
