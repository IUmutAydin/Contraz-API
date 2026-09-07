package com.founder.notificationservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

public enum BusinessErrorCodes {

    NOTIFICATION_NOT_FOUND(600, NOT_FOUND, "Notification not found"),
    VALIDATION_ERROR(690, BAD_REQUEST, "Validation failed"),
    RESOURCE_CONFLICT(691, CONFLICT, "Resource conflict"),
    SERVER_ERROR(692, INTERNAL_SERVER_ERROR, "Unexpected server error"),
    INVALID_PARAMETER(693, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(694, BAD_REQUEST, "Request is invalid"),
    AUTHENTICATION_REQUIRED(695, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(696, FORBIDDEN, "Access to this resource is denied");

    @Getter
    private final int code;
    @Getter
    private final HttpStatus httpStatus;
    @Getter
    private final String message;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }
}
