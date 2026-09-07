package com.founder.fileservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    FILE_NOT_FOUND(500, NOT_FOUND, "File not found"),
    FILE_TOO_LARGE(501, CONTENT_TOO_LARGE, "File exceeds maximum allowed size"),
    UNSUPPORTED_FILE_TYPE(502, UNSUPPORTED_MEDIA_TYPE, "File type is not supported"),
    FILE_ACCESS_FORBIDDEN(503, FORBIDDEN, "You do not have permission to access this file"),
    FILE_STATE_INVALID(504, BAD_REQUEST, "File is not in a confirmable state"),
    CLUB_ACCESS_FORBIDDEN(510, FORBIDDEN, "Club access denied"),
    VALIDATION_ERROR(590, BAD_REQUEST, "Validation failed"),
    RESOURCE_CONFLICT(591, CONFLICT, "Resource conflict"),
    SERVER_ERROR(592, INTERNAL_SERVER_ERROR, "Unexpected server error"),
    INVALID_PARAMETER(593, BAD_REQUEST, "Request parameter is invalid"),
    INVALID_REQUEST(594, BAD_REQUEST, "Request is invalid"),
    AUTHENTICATION_REQUIRED(595, UNAUTHORIZED, "Authentication is required"),
    ACCESS_DENIED(596, FORBIDDEN, "Access to this resource is denied"),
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
