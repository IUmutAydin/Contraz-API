package com.founder.userservice.unit.exception;

import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.exception.handler.ErrorResponseFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseFactoryTest {

    private final ErrorResponseFactory factory = new ErrorResponseFactory();

    @Test
    void response_shouldCreateCanonicalErrorBody() {
        var response = factory.response(
                BusinessErrorCodes.USER_NOT_FOUND,
                "/users/42");

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("USER_NOT_FOUND");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(310);
        assertThat(response.getBody().message()).isEqualTo("User not found");
        assertThat(response.getBody().path()).isEqualTo("/users/42");
    }

    @Test
    void response_shouldKeepValidationErrorsGroupedByField() {
        var errors = Map.of("email", List.of("must be a well-formed email address"));

        var response = factory.response(
                BusinessErrorCodes.VALIDATION_ERROR,
                "/users",
                errors);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().validationErrors())
                .containsEntry("email", List.of("must be a well-formed email address"));
    }
}
