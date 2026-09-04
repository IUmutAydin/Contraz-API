package com.founder.notificationservice.unit.exception;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import com.founder.notificationservice.exception.handler.ErrorResponseFactory;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseFactoryTest {

    private final ErrorResponseFactory factory = new ErrorResponseFactory();

    @Test
    void response_shouldCreateCanonicalErrorBody() {
        var response = factory.response(
                BusinessErrorCodes.NOTIFICATION_NOT_FOUND,
                "Notification not found",
                "/notifications/42");

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("NOTIFICATION_NOT_FOUND");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(600);
        assertThat(response.getBody().title()).isEqualTo("Notification not found");
        assertThat(response.getBody().message()).isEqualTo("Notification not found");
        assertThat(response.getBody().path()).isEqualTo("/notifications/42");
    }

    @Test
    void response_shouldKeepValidationErrorsGroupedByField() {
        var errors = Map.of("limit", List.of("must be less than or equal to 50"));

        var response = factory.response(
                BusinessErrorCodes.VALIDATION_ERROR,
                BusinessErrorCodes.VALIDATION_ERROR.getDescription(),
                "/notifications",
                errors);

        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().validationErrors())
                .containsEntry("limit", List.of("must be less than or equal to 50"));
    }
}
