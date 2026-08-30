package com.founder.debateapp.unit.exception.handler;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void codes_areSequentialWithinDebateRange() {
        var values = BusinessErrorCodes.values();
        for (int index = 0; index < values.length; index++) {
            assertThat(values[index].getCode()).isEqualTo(400 + index);
        }
    }
}
