package com.founder.fileservice.exception.handler;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import static org.springframework.http.HttpStatus.*;

public enum BusinessErrorCodes {

    FILE_NOT_FOUND(500, NOT_FOUND, "File not found"),
    FILE_TOO_LARGE(501, CONTENT_TOO_LARGE, "File exceeds maximum allowed size"),
    UNSUPPORTED_FILE_TYPE(502, UNSUPPORTED_MEDIA_TYPE, "File type is not supported"),
    FILE_OWNERSHIP_ERROR(503, FORBIDDEN, "You do not have permission to access this file"),
    CLUB_ACCESS_DENIED(504, FORBIDDEN, "Club access denied"),
    CLUB_BANNER_NOT_FOUND(505, NOT_FOUND, "Club banner not found"),
    CLUB_BANNER_STATE_INVALID(506, BAD_REQUEST, "Club banner is not in a confirmable state"),
    CLUB_BANNER_ACCESS_DENIED(507, FORBIDDEN, "You do not have permission to access this club banner"),
    VALIDATION_ERROR(508, BAD_REQUEST, "Validation error"),
    DATA_INTEGRITY_ERROR(509, CONFLICT, "Data integrity violation"),
    INTERNAL_ERROR(510, INTERNAL_SERVER_ERROR, "An unexpected error occurred"),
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
