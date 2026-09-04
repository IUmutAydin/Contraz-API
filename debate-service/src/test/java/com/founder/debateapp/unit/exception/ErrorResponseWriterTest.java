package com.founder.debateapp.unit.exception;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import com.founder.debateapp.exception.handler.ErrorResponseFactory;
import com.founder.debateapp.exception.handler.ErrorResponseWriter;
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
        var request = request("/debates/42");
        var response = new MockHttpServletResponse();

        writer.write(request, response, BusinessErrorCodes.DEBATE_NOT_FOUND, "Debate not found");

        var json = new ObjectMapper().readTree(response.getContentAsString());
        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getContentType()).startsWith("application/json");
        assertThat(json.get("code").asText()).isEqualTo("DEBATE_NOT_FOUND");
        assertThat(json.get("businessErrorCode").asInt()).isEqualTo(400);
        assertThat(json.get("path").asText()).isEqualTo("/debates/42");
    }

    private MockHttpServletRequest request(String uri) {
        var request = new MockHttpServletRequest();
        request.setRequestURI(uri);
        return request;
    }
}
