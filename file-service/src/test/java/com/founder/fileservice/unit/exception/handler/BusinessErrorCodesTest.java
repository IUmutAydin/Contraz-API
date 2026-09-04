package com.founder.fileservice.unit.exception.handler;

import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpStatus.*;

class BusinessErrorCodesTest {

    @Test
    void fileCodes_areSequentialWithinFileRange() {
        var values = BusinessErrorCodes.values();
        for (int index = 2; index < values.length; index++) {
            assertThat(values[index].getCode()).isEqualTo(498 + index);
        }
        assertThat(BusinessErrorCodes.AUTHENTICATION_REQUIRED.getCode()).isEqualTo(511);
        assertThat(BusinessErrorCodes.ACCESS_DENIED.getCode()).isEqualTo(512);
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
    void fileAccessDenied_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_ACCESS_DENIED.getCode()).isEqualTo(503);
        assertThat(BusinessErrorCodes.FILE_ACCESS_DENIED.getHttpStatus()).isEqualTo(FORBIDDEN);
        assertThat(BusinessErrorCodes.FILE_ACCESS_DENIED.getDescription()).isEqualTo("You do not have permission to access this file");
    }

    @Test
    void fileStateInvalid_hasCorrectValues() {
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getCode()).isEqualTo(505);
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getHttpStatus()).isEqualTo(BAD_REQUEST);
        assertThat(BusinessErrorCodes.FILE_STATE_INVALID.getDescription()).isEqualTo("File is not in a confirmable state");
    }

    @Test
    void validationError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(506);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getHttpStatus()).isEqualTo(BAD_REQUEST);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getDescription()).isEqualTo("Validation error");
    }

    @Test
    void internalError_hasCorrectValues() {
        assertThat(BusinessErrorCodes.INTERNAL_ERROR.getCode()).isEqualTo(508);
        assertThat(BusinessErrorCodes.INTERNAL_ERROR.getHttpStatus()).isEqualTo(INTERNAL_SERVER_ERROR);
        assertThat(BusinessErrorCodes.INTERNAL_ERROR.getDescription()).isEqualTo("An unexpected error occurred");
    }
}
