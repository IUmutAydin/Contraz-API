package com.founder.fileservice.unit.service;

import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.*;

class BusinessErrorCodesTest {

    @Test
    void noCode_hasCorrectValues() {
        assertThat(BusinessErrorCodes.NO_CODE.getCode()).isEqualTo(0);
        assertThat(BusinessErrorCodes.NO_CODE.getHttpStatus()).isEqualTo(NOT_IMPLEMENTED);
        assertThat(BusinessErrorCodes.NO_CODE.getDescription()).isEqualTo("No code");
    }

    @Test
    void fileNotFound_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getCode()).isEqualTo(500);
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getHttpStatus()).isEqualTo(NOT_FOUND);
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getDescription()).isEqualTo("File not found");
    }

    @Test
    void fileTooLarge_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_TOO_LARGE.getCode()).isEqualTo(501);
        assertThat(BusinessErrorCodes.FILE_TOO_LARGE.getHttpStatus()).isEqualTo(CONTENT_TOO_LARGE);
        assertThat(BusinessErrorCodes.FILE_TOO_LARGE.getDescription()).isEqualTo("File exceeds maximum allowed size");
    }

    @Test
    void unsupportedFileType_hasCorrectValues() {
        assertThat(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE.getCode()).isEqualTo(502);
        assertThat(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE.getHttpStatus()).isEqualTo(UNSUPPORTED_MEDIA_TYPE);
        assertThat(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE.getDescription()).isEqualTo("File type is not supported");
    }

    @Test
    void fileCorrupted_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_CORRUPTED.getCode()).isEqualTo(503);
        assertThat(BusinessErrorCodes.FILE_CORRUPTED.getHttpStatus()).isEqualTo(BAD_REQUEST);
        assertThat(BusinessErrorCodes.FILE_CORRUPTED.getDescription()).isEqualTo("File content does not match declared type");
    }

    @Test
    void fileOwnershipError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_OWNERSHIP_ERROR.getCode()).isEqualTo(504);
        assertThat(BusinessErrorCodes.FILE_OWNERSHIP_ERROR.getHttpStatus()).isEqualTo(FORBIDDEN);
        assertThat(BusinessErrorCodes.FILE_OWNERSHIP_ERROR.getDescription()).isEqualTo("You do not have permission to access this file");
    }

    @Test
    void participantCheckFailed_hasCorrectValues() {
        assertThat(BusinessErrorCodes.PARTICIPANT_CHECK_FAILED.getCode()).isEqualTo(505);
        assertThat(BusinessErrorCodes.PARTICIPANT_CHECK_FAILED.getHttpStatus()).isEqualTo(FORBIDDEN);
        assertThat(BusinessErrorCodes.PARTICIPANT_CHECK_FAILED.getDescription()).isEqualTo("Participant verification failed");
    }

    @Test
    void validationError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(510);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getHttpStatus()).isEqualTo(BAD_REQUEST);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getDescription()).isEqualTo("Validation error");
    }

    @Test
    void internalError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.INTERNAL_ERROR.getCode()).isEqualTo(599);
        assertThat(BusinessErrorCodes.INTERNAL_ERROR.getHttpStatus()).isEqualTo(INTERNAL_SERVER_ERROR);
        assertThat(BusinessErrorCodes.INTERNAL_ERROR.getDescription()).isEqualTo("An unexpected error occurred");
    }
}
