package com.founder.gateway.unit.exception.handler;

import com.founder.gateway.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void rateLimitCode_usesGatewayRange() {
        assertThat(BusinessErrorCodes.RATE_LIMIT_EXCEEDED.getCode()).isEqualTo(700);
    }
}
