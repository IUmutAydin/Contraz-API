package com.founder.notificationservice.unit.exception.handler;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void codes_areSequentialWithinDomainRanges() {
        assertThat(BusinessErrorCodes.NOTIFICATION_NOT_FOUND.getCode()).isEqualTo(600);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(690);
        assertThat(BusinessErrorCodes.RESOURCE_CONFLICT.getCode()).isEqualTo(691);
        assertThat(BusinessErrorCodes.SERVER_ERROR.getCode()).isEqualTo(692);
        assertThat(BusinessErrorCodes.INVALID_PARAMETER.getCode()).isEqualTo(693);
        assertThat(BusinessErrorCodes.INVALID_REQUEST.getCode()).isEqualTo(694);
        assertThat(BusinessErrorCodes.AUTHENTICATION_REQUIRED.getCode()).isEqualTo(695);
        assertThat(BusinessErrorCodes.ACCESS_DENIED.getCode()).isEqualTo(696);
    }
}
