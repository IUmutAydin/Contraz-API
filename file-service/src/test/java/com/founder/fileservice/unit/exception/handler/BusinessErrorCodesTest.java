package com.founder.fileservice.unit.exception.handler;

import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.*;

class BusinessErrorCodesTest {

    @Test
    void codes_areSequentialWithinDomainRanges() {
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getCode()).isEqualTo(500);
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getCode()).isEqualTo(504);
        assertThat(BusinessErrorCodes.CLUB_ACCESS_FORBIDDEN.getCode()).isEqualTo(510);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(590);
        assertThat(BusinessErrorCodes.ACCESS_DENIED.getCode()).isEqualTo(596);
    }

    @Test
    void fileNotFound_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getCode()).isEqualTo(500);
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getHttpStatus()).isEqualTo(NOT_FOUND);
        assertThat(BusinessErrorCodes.FILE_NOT_FOUND.getMessage()).isEqualTo("File not found");
    }

    @Test
    void fileTooLarge_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_TOO_LARGE.getCode()).isEqualTo(501);
        assertThat(BusinessErrorCodes.FILE_TOO_LARGE.getHttpStatus()).isEqualTo(CONTENT_TOO_LARGE);
        assertThat(BusinessErrorCodes.FILE_TOO_LARGE.getMessage()).isEqualTo("File exceeds maximum allowed size");
    }

    @Test
    void unsupportedFileType_hasCorrectValues() {
        assertThat(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE.getCode()).isEqualTo(502);
        assertThat(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE.getHttpStatus()).isEqualTo(UNSUPPORTED_MEDIA_TYPE);
        assertThat(BusinessErrorCodes.UNSUPPORTED_FILE_TYPE.getMessage()).isEqualTo("File type is not supported");
    }

    @Test
    void fileAccessForbidden_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_ACCESS_FORBIDDEN.getCode()).isEqualTo(503);
        assertThat(BusinessErrorCodes.FILE_ACCESS_FORBIDDEN.getHttpStatus()).isEqualTo(FORBIDDEN);
        assertThat(BusinessErrorCodes.FILE_ACCESS_FORBIDDEN.getMessage()).isEqualTo("You do not have permission to access this file");
    }

    @Test
    void fileStateInvalid_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getCode()).isEqualTo(504);
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getHttpStatus()).isEqualTo(BAD_REQUEST);
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getMessage()).isEqualTo("File is not in a confirmable state");
    }

    @Test
    void validationError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(590);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getHttpStatus()).isEqualTo(BAD_REQUEST);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getMessage()).isEqualTo("Validation failed");
    }

    @Test
    void serverError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.SERVER_ERROR.getCode()).isEqualTo(592);
        assertThat(BusinessErrorCodes.SERVER_ERROR.getHttpStatus()).isEqualTo(INTERNAL_SERVER_ERROR);
        assertThat(BusinessErrorCodes.SERVER_ERROR.getMessage()).isEqualTo("Unexpected server error");
    }
}
