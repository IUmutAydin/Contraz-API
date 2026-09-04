package com.founder.notificationservice.unit.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import com.founder.notificationservice.exception.handler.ErrorResponseFactory;
import com.founder.notificationservice.exception.handler.ErrorResponseWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseWriterTest {

    private ErrorResponseWriter writer;

    @BeforeEach
    void setUp() {
        writer = new ErrorResponseWriter(
                new ObjectMapper().registerModule(new JavaTimeModule()),
                new ErrorResponseFactory());
    }

    @Test
    void write_shouldSerializeCanonicalErrorResponse() throws Exception {
        var request = request("/notifications/42");
        var response = new MockHttpServletResponse();

        writer.write(request, response,
                BusinessErrorCodes.NOTIFICATION_NOT_FOUND, "Notification not found");

        var json = new ObjectMapper().readTree(response.getContentAsString());
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(json.get("code").asText()).isEqualTo("NOTIFICATION_NOT_FOUND");
        assertThat(json.get("businessErrorCode").asInt()).isEqualTo(600);
        assertThat(json.get("path").asText()).isEqualTo("/notifications/42");
    }

    private MockHttpServletRequest request(String uri) {
        var request = new MockHttpServletRequest();
        request.setRequestURI(uri);
        return request;
    }
}
