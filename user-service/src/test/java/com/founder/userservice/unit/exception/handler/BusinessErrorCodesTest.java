package com.founder.userservice.unit.exception.handler;

import com.founder.userservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void codes_areSequentialWithinDomainRanges() {
        assertThat(BusinessErrorCodes.BAD_CREDENTIALS.getCode()).isEqualTo(300);
        assertThat(BusinessErrorCodes.ACCOUNT_LOCKED.getCode()).isEqualTo(307);
        assertThat(BusinessErrorCodes.USER_NOT_FOUND.getCode()).isEqualTo(310);
        assertThat(BusinessErrorCodes.USER_ALREADY_EXISTS.getCode()).isEqualTo(311);
        assertThat(BusinessErrorCodes.SOCIAL_SELF_INTERACTION.getCode()).isEqualTo(320);
        assertThat(BusinessErrorCodes.SOCIAL_INTERACTION_BLOCKED.getCode()).isEqualTo(321);
        assertThat(BusinessErrorCodes.CLUB_NOT_FOUND.getCode()).isEqualTo(330);
        assertThat(BusinessErrorCodes.MEMBERSHIP_CONFLICT.getCode()).isEqualTo(333);
        assertThat(BusinessErrorCodes.EMAIL_SEND_FAILED.getCode()).isEqualTo(340);
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(390);
        assertThat(BusinessErrorCodes.ACCESS_DENIED.getCode()).isEqualTo(396);
    }
}
