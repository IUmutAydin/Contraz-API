package com.founder.userservice.unit.service.legal;

import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.legal.MinimumAgePolicy;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MinimumAgePolicyTest {

    @Test
    void requireAdult_acceptsUserOnEighteenthBirthdayInUtc() {
        var policy = policyAt("2026-10-10T00:05:00Z");

        assertThatCode(() -> policy.requireAdult(LocalDate.of(2008, 10, 10)))
                .doesNotThrowAnyException();
    }

    @Test
    void requireAdult_rejectsUserOneDayBeforeEighteenthBirthday() {
        var policy = policyAt("2026-10-10T23:59:00Z");

        assertAgeRejected(() -> policy.requireAdult(LocalDate.of(2008, 10, 11)));
    }

    @Test
    void requireAdult_rejectsFutureAndMissingBirthDate() {
        var policy = policyAt("2026-10-10T12:00:00Z");

        assertAgeRejected(() -> policy.requireAdult(LocalDate.of(2027, 1, 1)));
        assertAgeRejected(() -> policy.requireAdult(null));
    }

    @Test
    void requireAdult_treatsFebruaryTwentyNinthAsTurningEighteenOnFebruaryTwentyEighth() {
        var policy = policyAt("2026-02-28T23:59:00Z");

        assertThatCode(() -> policy.requireAdult(LocalDate.of(2008, 2, 29)))
                .doesNotThrowAnyException();
        assertAgeRejected(() -> policyAt("2026-02-27T23:59:00Z")
                .requireAdult(LocalDate.of(2008, 2, 29)));
    }

    private MinimumAgePolicy policyAt(String instant) {
        return new MinimumAgePolicy(Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    private void assertAgeRejected(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET);
    }
}
