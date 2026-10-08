package com.founder.debateservice.unit.exception.handler;

import com.founder.debateservice.exception.handler.BusinessErrorCodes;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessErrorCodesTest {

    @Test
    void domainCodes_areSequentialWithinDomainRanges() {
        assertThat(BusinessErrorCodes.DEBATE_NOT_FOUND.getCode()).isEqualTo(400);
        assertThat(BusinessErrorCodes.MANAGEMENT_PERMISSION_REQUIRED.getCode()).isEqualTo(406);
        assertThat(BusinessErrorCodes.PARTICIPATION_REQUIRED.getCode()).isEqualTo(410);
        assertThat(BusinessErrorCodes.INVITATION_NOT_ALLOWED.getCode()).isEqualTo(417);
        assertThat(BusinessErrorCodes.CLUB_NOT_FOUND.getCode()).isEqualTo(420);
        assertThat(BusinessErrorCodes.CLUB_ID_IMMUTABLE.getCode()).isEqualTo(423);
        assertThat(BusinessErrorCodes.CONTENT_OWNER_REQUIRED.getCode()).isEqualTo(430);
        assertThat(BusinessErrorCodes.TAG_NOT_FOUND.getCode()).isEqualTo(435);
        assertThat(BusinessErrorCodes.OBSERVER_SIDE_REQUIRED.getCode()).isEqualTo(440);
        assertThat(BusinessErrorCodes.MVP_CANDIDATE_INELIGIBLE.getCode()).isEqualTo(444);
        assertThat(BusinessErrorCodes.VOICE_PROVIDER_UNAVAILABLE.getCode()).isEqualTo(450);
        assertThat(BusinessErrorCodes.VOICE_ACTION_FORBIDDEN.getCode()).isEqualTo(451);
    }

    @Test
    void commonCodes_areSequentialAndHaveStaticMessages() {
        assertThat(BusinessErrorCodes.VALIDATION_ERROR.getCode()).isEqualTo(490);
        assertThat(BusinessErrorCodes.RESOURCE_CONFLICT.getCode()).isEqualTo(491);
        assertThat(BusinessErrorCodes.SERVER_ERROR.getCode()).isEqualTo(492);
        assertThat(BusinessErrorCodes.INVALID_PARAMETER.getCode()).isEqualTo(493);
        assertThat(BusinessErrorCodes.INVALID_REQUEST.getCode()).isEqualTo(494);
        assertThat(BusinessErrorCodes.AUTHENTICATION_REQUIRED.getCode()).isEqualTo(495);
        assertThat(BusinessErrorCodes.ACCESS_DENIED.getCode()).isEqualTo(496);
        assertThat(BusinessErrorCodes.OBSERVER_SIDE_REQUIRED.getMessage())
                .isEqualTo("Only OBSERVER-side participants can vote");
    }
}
