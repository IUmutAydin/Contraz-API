package com.founder.userservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    BAD_CREDENTIALS(300, UNAUTHORIZED, "Login and / or Password is incorrect"),
    ACTIVATION_TOKEN_INVALID(301, BAD_REQUEST, "Activation token is invalid"),
    USER_NOT_FOUND(302, NOT_FOUND, "User not found"),
    USER_ALREADY_EXISTS(303, CONFLICT, "User already exists"),
    ACCOUNT_ALREADY_ACTIVATED(304, BAD_REQUEST, "Account is already activated"),
    PASSWORD_MISMATCH(305, BAD_REQUEST, "Password confirmation does not match"),
    INCORRECT_PASSWORD(306, BAD_REQUEST, "Current password is incorrect"),
    REFRESH_TOKEN_INVALID(307, UNAUTHORIZED, "Refresh token is invalid or expired"),
    ACCOUNT_DISABLED(308, FORBIDDEN, "Account is disabled"),
    ACCOUNT_LOCKED(309, FORBIDDEN, "Account is locked"),
    SELF_SOCIAL_INTERACTION(310, BAD_REQUEST, "A user cannot follow or block themselves"),
    BLOCKED_USER_INTERACTION(311, FORBIDDEN, "This social interaction is blocked"),
    CLUB_NOT_FOUND(312, NOT_FOUND, "Club not found"),
    CLUB_ACCESS_DENIED(313, FORBIDDEN, "Club access denied"),
    CLUB_MEMBERSHIP_NOT_FOUND(314, NOT_FOUND, "Club membership not found"),
    CLUB_MEMBERSHIP_CONFLICT(315, CONFLICT, "Club membership operation is not allowed"),
    EMAIL_SEND_FAILED(316, INTERNAL_SERVER_ERROR, "Failed to send email"),
    VALIDATION_ERROR(317, BAD_REQUEST, "Validation error"),
    DATA_INTEGRITY_ERROR(318, CONFLICT, "Data integrity violation"),
    INTERNAL_ERROR(319, INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
    AUTHENTICATION_REQUIRED(320, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(321, FORBIDDEN, "Access to this resource is denied"),
    INVALID_PARAMETER(322, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(323, BAD_REQUEST, "Request is invalid"),
    ;

    @Getter
    private final int code;
    @Getter
    private final String description;
    @Getter
    private final HttpStatus httpStatus;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String description) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.description = description;
    }
}
