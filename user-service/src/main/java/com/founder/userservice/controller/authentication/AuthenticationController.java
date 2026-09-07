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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"))),
            @ApiResponse(responseCode = "409", description = "User with given email or username already exists",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_ALREADY_EXISTS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":409,\"code\":\"USER_ALREADY_EXISTS\",\"businessErrorCode\":311,\"message\":\"User already exists\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_FAILED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"EMAIL_SEND_FAILED\",\"businessErrorCode\":340,\"message\":\"Failed to send email\",\"path\":\"/api/v1/resource\"}")))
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}")))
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"))),
            @ApiResponse(responseCode = "401", description = "Invalid email or password",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "BAD_CREDENTIALS",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"BAD_CREDENTIALS\",\"businessErrorCode\":300,\"message\":\"Login and / or Password is incorrect\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "403", description = "Account disabled or locked",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = {
                                    @ExampleObject(name = "ACCOUNT_DISABLED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"ACCOUNT_DISABLED\",\"businessErrorCode\":306,\"message\":\"Account is disabled\",\"path\":\"/api/v1/resource\"}"),
                                    @ExampleObject(name = "ACCOUNT_LOCKED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":403,\"code\":\"ACCOUNT_LOCKED\",\"businessErrorCode\":307,\"message\":\"Account is locked\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"))),
            @ApiResponse(responseCode = "401", description = "Invalid or expired refresh token",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "REFRESH_TOKEN_INVALID",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":401,\"code\":\"REFRESH_TOKEN_INVALID\",\"businessErrorCode\":305,\"message\":\"Refresh token is invalid or expired\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"))),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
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
                                    @ExampleObject(name = "VERIFICATION_TOKEN_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VERIFICATION_TOKEN_INVALID\",\"businessErrorCode\":301,\"message\":\"Verification token is invalid\",\"path\":\"/api/v1/resource\"}"),
                                    @ExampleObject(name = "ACCOUNT_ALREADY_ACTIVATED",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"ACCOUNT_ALREADY_ACTIVATED\",\"businessErrorCode\":302,\"message\":\"Account is already activated\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"ACCOUNT_ALREADY_ACTIVATED\",\"businessErrorCode\":302,\"message\":\"Account is already activated\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "404", description = "No user found with the given email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "USER_NOT_FOUND",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":404,\"code\":\"USER_NOT_FOUND\",\"businessErrorCode\":310,\"message\":\"User not found\",\"path\":\"/api/v1/resource\"}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_FAILED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"EMAIL_SEND_FAILED\",\"businessErrorCode\":340,\"message\":\"Failed to send email\",\"path\":\"/api/v1/resource\"}")))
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
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"))),
            @ApiResponse(responseCode = "500", description = "Failed to send email",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "EMAIL_SEND_FAILED",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"EMAIL_SEND_FAILED\",\"businessErrorCode\":340,\"message\":\"Failed to send email\",\"path\":\"/api/v1/resource\"}")))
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
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VALIDATION_ERROR\",\"businessErrorCode\":390,\"message\":\"Validation failed\",\"path\":\"/api/v1/resource\",\"validationErrors\":{\"field\":[\"Validation failed\"]}}"),
                                    @ExampleObject(name = "VERIFICATION_TOKEN_INVALID",
                                            value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":400,\"code\":\"VERIFICATION_TOKEN_INVALID\",\"businessErrorCode\":301,\"message\":\"Verification token is invalid\",\"path\":\"/api/v1/resource\"}")
                            })),
            @ApiResponse(responseCode = "500", description = "Internal server error",
                    content = @Content(mediaType = "application/json",
                            schema = @Schema(implementation = ExceptionResponse.class),
                            examples = @ExampleObject(name = "SERVER_ERROR",
                                    value = "{\"timestamp\":\"2026-07-07T10:30:00Z\",\"status\":500,\"code\":\"SERVER_ERROR\",\"businessErrorCode\":392,\"message\":\"Unexpected server error\",\"path\":\"/api/v1/resource\"}")))
    })
    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody PasswordResetRequest request) {
        authenticationService.resetPassword(request.token(), request.newPassword());
        return ResponseEntity.ok().build();
    }
}
