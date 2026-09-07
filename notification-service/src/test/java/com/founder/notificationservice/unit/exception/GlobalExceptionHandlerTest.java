package com.founder.notificationservice.unit.exception;

import com.founder.notificationservice.exception.handler.ErrorResponseFactory;
import com.founder.notificationservice.exception.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler(new ErrorResponseFactory());

    @Test
    void handleIllegalArgument_internalMessage_returnsSafeInvalidRequestResponse() {
        var request = request("/notifications");

        var response = handler.handleIllegalArgument(
                new IllegalArgumentException("internal database detail"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("INVALID_REQUEST");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(694);
        assertThat(response.getBody().message()).isEqualTo("Request is invalid");
        assertThat(response.getBody().message()).doesNotContain("internal database detail");
    }

    @Test
    void handleUnexpected_internalMessage_returnsSafeInternalErrorResponse() {
        var request = request("/notifications");

        var response = handler.handleUnexpected(
                new RuntimeException("internal database detail"), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("SERVER_ERROR");
        assertThat(response.getBody().businessErrorCode()).isEqualTo(692);
        assertThat(response.getBody().message()).isEqualTo("Unexpected server error");
        assertThat(response.getBody().message()).doesNotContain("internal database detail");
    }

    private MockHttpServletRequest request(String uri) {
        var request = new MockHttpServletRequest();
        request.setRequestURI(uri);
        return request;
    }
}
