package com.founder.gateway.unit.exception.handler;

import com.founder.gateway.error.GatewayErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void rateLimitCode_usesGatewayRange() {
        assertThat(GatewayErrorCodes.RATE_LIMIT_EXCEEDED.getCode()).isEqualTo(710);
    }
}
