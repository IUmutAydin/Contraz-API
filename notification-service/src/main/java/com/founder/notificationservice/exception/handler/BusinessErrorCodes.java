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
    INVALID_REQUEST(601, BAD_REQUEST, "Notification request is invalid"),
    VALIDATION_ERROR(602, BAD_REQUEST, "Validation error"),
    DATA_INTEGRITY_ERROR(603, CONFLICT, "Data integrity violation"),
    INTERNAL_ERROR(604, INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
    AUTHENTICATION_REQUIRED(605, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(606, FORBIDDEN, "Access to this resource is denied"),
    INVALID_PARAMETER(607, BAD_REQUEST, "Request parameter is invalid");

    @Getter
    private final int code;
    @Getter
    private final HttpStatus httpStatus;
    @Getter
    private final String description;

    BusinessErrorCodes(int code, HttpStatus httpStatus, String description) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.description = description;
    }
}
