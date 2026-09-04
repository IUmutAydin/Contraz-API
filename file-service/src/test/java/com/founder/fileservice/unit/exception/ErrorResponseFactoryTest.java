package com.founder.fileservice.unit.exception;

import com.founder.fileservice.exception.handler.BusinessErrorCodes;
import com.founder.fileservice.exception.handler.ErrorResponseFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseFactoryTest {

    private final ErrorResponseFactory factory = new ErrorResponseFactory();

    @Test
    void response_shouldCreateCanonicalErrorBody() {
        var response = factory.response(
                BusinessErrorCodes.FILE_NOT_FOUND,
                "File not found with id: 42",
                "/files/42");

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("FILE_NOT_FOUND");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(500);
        assertThat(response.getBody().title()).isEqualTo("File not found");
        assertThat(response.getBody().message()).isEqualTo("File not found with id: 42");
        assertThat(response.getBody().path()).isEqualTo("/files/42");
    }

    @Test
    void response_shouldKeepValidationErrorsGroupedByField() {
        var errors = Map.of("file", List.of("must not be null"));

        var response = factory.response(
                BusinessErrorCodes.VALIDATION_ERROR,
                BusinessErrorCodes.VALIDATION_ERROR.getDescription(),
                "/files",
                errors);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().validationErrors()).containsEntry("file", List.of("must not be null"));
    }
}
