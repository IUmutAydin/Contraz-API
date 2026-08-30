package com.founder.notificationservice.unit.exception.handler;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void codes_areSequentialWithinNotificationRange() {
        var values = BusinessErrorCodes.values();
        for (int index = 0; index < values.length; index++) {
            assertThat(values[index].getCode()).isEqualTo(600 + index);
        }
    }
}
