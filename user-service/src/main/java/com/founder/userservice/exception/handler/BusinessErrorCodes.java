package com.founder.userservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    BAD_CREDENTIALS(300, UNAUTHORIZED, "Login and / or Password is incorrect"),
    VERIFICATION_TOKEN_INVALID(301, BAD_REQUEST, "Verification token is invalid"),
    ACCOUNT_ALREADY_ACTIVATED(302, BAD_REQUEST, "Account is already activated"),
    PASSWORD_MISMATCH(303, BAD_REQUEST, "Password confirmation does not match"),
    INCORRECT_PASSWORD(304, BAD_REQUEST, "Current password is incorrect"),
    REFRESH_TOKEN_INVALID(305, UNAUTHORIZED, "Refresh token is invalid or expired"),
    ACCOUNT_DISABLED(306, FORBIDDEN, "Account is disabled"),
    ACCOUNT_LOCKED(307, FORBIDDEN, "Account is locked"),
    USER_NOT_FOUND(310, NOT_FOUND, "User not found"),
    USER_ALREADY_EXISTS(311, CONFLICT, "User already exists"),
    SOCIAL_SELF_INTERACTION(320, BAD_REQUEST, "A user cannot follow or block themselves"),
    SOCIAL_INTERACTION_BLOCKED(321, FORBIDDEN, "This social interaction is blocked"),
    CLUB_NOT_FOUND(330, NOT_FOUND, "Club not found"),
    CLUB_ACCESS_FORBIDDEN(331, FORBIDDEN, "Club access denied"),
    MEMBERSHIP_NOT_FOUND(332, NOT_FOUND, "Club membership not found"),
    MEMBERSHIP_CONFLICT(333, CONFLICT, "Club membership operation is not allowed"),
    EMAIL_SEND_FAILED(340, INTERNAL_SERVER_ERROR, "Failed to send email"),
    MODERATION_REPORT_NOT_FOUND(350, NOT_FOUND, "Moderation report not found"),
    MODERATION_ACTION_INVALID(351, BAD_REQUEST, "Moderation action is invalid"),
    MODERATION_REPORT_STATE_INVALID(352, BAD_REQUEST, "Moderation report state is invalid"),
    MODERATION_EVIDENCE_FAILED(353, INTERNAL_SERVER_ERROR, "Failed to create moderation evidence"),
    MODERATION_TARGET_INVALID(354, BAD_REQUEST, "Moderation target is invalid"),
    VALIDATION_ERROR(390, BAD_REQUEST, "Validation failed"),
    RESOURCE_CONFLICT(391, CONFLICT, "Resource conflict"),
    SERVER_ERROR(392, INTERNAL_SERVER_ERROR, "Unexpected server error"),
    INVALID_PARAMETER(393, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(394, BAD_REQUEST, "Request is invalid"),
    AUTHENTICATION_REQUIRED(395, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(396, FORBIDDEN, "Access to this resource is denied"),
    ;

    @Getter
    private final int code;
    @Getter
    private final String message;
    @Getter
    private final HttpStatus httpStatus;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
