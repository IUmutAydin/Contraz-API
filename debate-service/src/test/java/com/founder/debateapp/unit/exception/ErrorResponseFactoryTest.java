package com.founder.debateapp.unit.exception;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import com.founder.debateapp.exception.handler.ErrorResponseFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseFactoryTest {

    private final ErrorResponseFactory factory = new ErrorResponseFactory();

    @Test
    void response_shouldCreateCanonicalErrorBody() {
        var response = factory.response(
                BusinessErrorCodes.DEBATE_NOT_FOUND,
                "Debate not found with id: 42",
                "/debates/42");

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("DEBATE_NOT_FOUND");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(400);
        assertThat(response.getBody().title()).isEqualTo("Debate not found");
        assertThat(response.getBody().message()).isEqualTo("Debate not found with id: 42");
        assertThat(response.getBody().path()).isEqualTo("/debates/42");
    }

    @Test
    void response_shouldKeepValidationErrorsGroupedByField() {
        var errors = Map.of("title", List.of("must not be blank"));

        var response = factory.response(
                BusinessErrorCodes.VALIDATION_ERROR,
                BusinessErrorCodes.VALIDATION_ERROR.getDescription(),
                "/debates",
                errors);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().validationErrors()).containsEntry("title", List.of("must not be blank"));
    }
}
