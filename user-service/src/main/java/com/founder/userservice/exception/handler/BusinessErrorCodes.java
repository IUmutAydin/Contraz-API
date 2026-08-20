package com.founder.userservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    NO_CODE(0, NOT_IMPLEMENTED, "No code"),

    BAD_CREDENTIALS(304, UNAUTHORIZED, "Login and / or Password is incorrect"),
    ACTIVATION_TOKEN_INVALID(305, BAD_REQUEST, "Activation token is invalid"),
    USER_NOT_FOUND(307, NOT_FOUND, "User not found"),
    USER_ALREADY_EXISTS(309, CONFLICT, "User already exists"),
    ACCOUNT_ALREADY_ACTIVATED(310, BAD_REQUEST, "Account is already activated"),
    PASSWORD_MISMATCH(311, BAD_REQUEST, "Password confirmation does not match"),
    INCORRECT_PASSWORD(312, BAD_REQUEST, "Current password is incorrect"),
    REFRESH_TOKEN_INVALID(313, UNAUTHORIZED, "Refresh token is invalid or expired"),
    ACCOUNT_DISABLED(314, FORBIDDEN, "Account is disabled"),
    ACCOUNT_LOCKED(315, FORBIDDEN, "Account is locked"),
    SELF_SOCIAL_INTERACTION(316, BAD_REQUEST, "A user cannot follow or block themselves"),
    BLOCKED_USER_INTERACTION(317, FORBIDDEN, "This social interaction is blocked"),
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
