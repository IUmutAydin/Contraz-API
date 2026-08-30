package com.founder.userservice.unit.exception.handler;

import com.founder.userservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void codes_areSequentialWithinUserRange() {
        var values = BusinessErrorCodes.values();
        for (int index = 0; index < values.length; index++) {
            assertThat(values[index].getCode()).isEqualTo(300 + index);
        }
    }
}
