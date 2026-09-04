package com.founder.gateway.unit.error;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.founder.gateway.error.ErrorResponseWriter;
import com.founder.gateway.error.ErrorResponseFactory;
import com.founder.gateway.error.GatewayErrorCodes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;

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
    void write_shouldSerializeCanonicalGatewayError() {
        var exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/debates").build());

        StepVerifier.create(writer.write(
                        exchange,
                        GatewayErrorCodes.RATE_LIMIT_EXCEEDED,
                        GatewayErrorCodes.RATE_LIMIT_EXCEEDED.getDescription()))
                .verifyComplete();

        DataBuffer body = DataBufferUtils.join(exchange.getResponse().getBody()).block();
        assertThat(body).isNotNull();
        try {
            String json = body.toString(StandardCharsets.UTF_8);
            assertThat(exchange.getResponse().getStatusCode().value()).isEqualTo(429);
            assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.CONTENT_TYPE))
                    .startsWith("application/json");
            assertThat(json).contains("\"code\":\"RATE_LIMIT_EXCEEDED\"");
            assertThat(json).contains("\"businessErrorCode\":702");
            assertThat(json).contains("\"path\":\"/api/v1/debates\"");
        } finally {
            DataBufferUtils.release(body);
        }
    }
}
