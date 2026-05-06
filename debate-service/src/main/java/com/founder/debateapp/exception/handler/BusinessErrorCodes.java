package com.founder.debateapp.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.NOT_IMPLEMENTED;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

public enum BusinessErrorCodes {

    NO_CODE(0, NOT_IMPLEMENTED, "No code"),

    // Auth & User (300-349)
    INCORRECT_CURRENT_PASSWORD(300, BAD_REQUEST, "Current password is incorrect"),
    NEW_PASSWORD_DOES_NOT_MATCH(301, BAD_REQUEST, "The new password does not match"),
    ACCOUNT_LOCKED(302, FORBIDDEN, "User account is locked"),
    ACCOUNT_DISABLED(303, FORBIDDEN, "User account is disabled"),
    BAD_CREDENTIALS(304, UNAUTHORIZED, "Login and / or Password is incorrect"),
    ACTIVATION_TOKEN_INVALID(305, BAD_REQUEST, "Activation token is invalid"),
    ACTIVATION_TOKEN_EXPIRED(306, BAD_REQUEST, "Activation token has expired"),
    USER_NOT_FOUND(307, NOT_FOUND, "User not found"),
    DUPLICATE_EMAIL(308, BAD_REQUEST, "Email is already registered"),
    USER_ALREADY_EXISTS(309, BAD_REQUEST, "User already exists"),
    ACCOUNT_ALREADY_ACTIVATED(310, BAD_REQUEST, "Account is already activated"),
    PASSWORD_MISMATCH(311, BAD_REQUEST, "Password confirmation does not match"),
    INCORRECT_PASSWORD(312, BAD_REQUEST, "Current password is incorrect"),
    OPERATION_NOT_PERMITTED(313, FORBIDDEN, "Operation not permitted"),

    // Debate (400-449)
    DEBATE_NOT_FOUND(400, NOT_FOUND, "Debate not found"),
    DEBATE_NOT_LIVE(401, FORBIDDEN, "Debate is not live"),
    DEBATE_ACCESS_DENIED(402, FORBIDDEN, "You do not have access to this debate"),
    NOT_PARTICIPANT(403, FORBIDDEN, "You are not a participant of this debate"),
    OBSERVER_NOT_ALLOWED(404, FORBIDDEN, "Observers cannot perform this action"),
    NOT_OWNER(405, FORBIDDEN, "You can only modify your own content"),
    ARGUMENT_NOT_FOUND(406, NOT_FOUND, "Argument not found"),
    MESSAGE_NOT_FOUND(407, NOT_FOUND, "Message not found"),
    JOIN_REQUEST_ALREADY_PENDING(408, BAD_REQUEST, "You already have a pending join request"),
    NOT_CREATOR_OR_MODERATOR(409, FORBIDDEN, "Only creator or moderator can perform this action"),
    CANNOT_REMOVE_CREATOR_ROLE(410, BAD_REQUEST, "Cannot remove creator role"),
    INVALID_DEBATE_STATUS(411, BAD_REQUEST, "Invalid debate status for this operation"),
    NOT_CREATOR(412, FORBIDDEN, "Only the creator can perform this action"),
    DEBATE_FULL(413, BAD_REQUEST, "Debate has reached maximum participant capacity"),
    TAG_NOT_FOUND(414, NOT_FOUND, "Tag not found"),
    ONLY_OBSERVER_CAN_VOTE(415, FORBIDDEN, "Only observers can vote"),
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
