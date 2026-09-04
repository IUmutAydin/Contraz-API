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
                "User not found with id: 42",
                "/users/42");

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("USER_NOT_FOUND");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(307);
        assertThat(response.getBody().title()).isEqualTo("User not found");
        assertThat(response.getBody().message()).isEqualTo("User not found with id: 42");
        assertThat(response.getBody().path()).isEqualTo("/users/42");
    }

    @Test
    void response_shouldKeepValidationErrorsGroupedByField() {
        var errors = Map.of("email", List.of("must be a well-formed email address"));

        var response = factory.response(
                BusinessErrorCodes.VALIDATION_ERROR,
                BusinessErrorCodes.VALIDATION_ERROR.getDescription(),
                "/users",
                errors);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().validationErrors())
                .containsEntry("email", List.of("must be a well-formed email address"));
    }
}
