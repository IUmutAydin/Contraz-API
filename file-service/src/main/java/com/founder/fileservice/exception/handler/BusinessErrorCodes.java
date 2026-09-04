package com.founder.fileservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    AUTHENTICATION_REQUIRED(300, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(301, FORBIDDEN, "Access to this resource is denied"),
    FILE_NOT_FOUND(500, NOT_FOUND, "File not found"),
    FILE_TOO_LARGE(501, CONTENT_TOO_LARGE, "File exceeds maximum allowed size"),
    UNSUPPORTED_FILE_TYPE(502, UNSUPPORTED_MEDIA_TYPE, "File type is not supported"),
    FILE_ACCESS_DENIED(503, FORBIDDEN, "You do not have permission to access this file"),
    CLUB_ACCESS_DENIED(504, FORBIDDEN, "Club access denied"),
    FILE_STATE_INVALID(505, BAD_REQUEST, "File is not in a confirmable state"),
    VALIDATION_ERROR(506, BAD_REQUEST, "Validation error"),
    DATA_INTEGRITY_ERROR(507, CONFLICT, "Data integrity violation"),
    INTERNAL_ERROR(508, INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
    INVALID_PARAMETER(509, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(510, BAD_REQUEST, "Request is invalid"),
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
