package com.founder.fileservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    NO_CODE(0, NOT_IMPLEMENTED, "No code"),

    FILE_NOT_FOUND(500, NOT_FOUND, "File not found"),
    FILE_TOO_LARGE(501, CONTENT_TOO_LARGE, "File exceeds maximum allowed size"),
    UNSUPPORTED_FILE_TYPE(502, UNSUPPORTED_MEDIA_TYPE, "File type is not supported"),
    FILE_OWNERSHIP_ERROR(504, FORBIDDEN, "You do not have permission to access this file"),
    PARTICIPANT_CHECK_FAILED(505, FORBIDDEN, "Participant verification failed"),
    VALIDATION_ERROR(510, BAD_REQUEST, "Validation error"),
    INTERNAL_ERROR(599, INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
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
