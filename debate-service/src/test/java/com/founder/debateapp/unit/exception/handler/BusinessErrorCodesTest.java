package com.founder.debateapp.unit.exception.handler;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void domainCodes_preserveDebateRange() {
        assertThat(BusinessErrorCodes.DEBATE_NOT_FOUND.getCode()).isEqualTo(400);
        assertThat(BusinessErrorCodes.SELF_VOTE_NOT_ALLOWED.getCode()).isEqualTo(433);
    }

    @Test
    void commonCodes_areAvailableForDownstreamSecurity() {
        assertThat(BusinessErrorCodes.AUTHENTICATION_REQUIRED.getCode()).isEqualTo(300);
        assertThat(BusinessErrorCodes.ACCESS_DENIED.getCode()).isEqualTo(301);
    }
}
