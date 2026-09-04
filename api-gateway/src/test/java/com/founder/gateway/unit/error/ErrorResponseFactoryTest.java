package com.founder.gateway.unit.error;

import com.founder.gateway.error.ErrorResponseFactory;
import com.founder.gateway.error.GatewayErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ErrorResponseFactoryTest {

    private final ErrorResponseFactory factory = new ErrorResponseFactory();

    @Test
    void body_shouldCreateCanonicalGatewayError() {
        var body = factory.body(
                GatewayErrorCodes.RATE_LIMIT_EXCEEDED,
                GatewayErrorCodes.RATE_LIMIT_EXCEEDED.getDescription(),
                "/api/v1/debates");

        assertThat(body.status()).isEqualTo(429);
        assertThat(body.code()).isEqualTo("RATE_LIMIT_EXCEEDED");
        assertThat(body.businessErrorCode()).isEqualTo(702);
        assertThat(body.title()).isEqualTo("Too many requests");
        assertThat(body.path()).isEqualTo("/api/v1/debates");
    }
}
