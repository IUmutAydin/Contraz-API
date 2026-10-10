package com.founder.userservice.service.legal;

import com.founder.userservice.exception.error.legal.LegalException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.AGE_REQUIREMENT_NOT_MET;

@Service
@RequiredArgsConstructor
public class MinimumAgePolicy {

    private static final int MINIMUM_AGE = 18;

    private final Clock applicationClock;

    public void requireAdult(LocalDate birthDate) {
        if (birthDate == null || birthDate.plusYears(MINIMUM_AGE).isAfter(LocalDate.now(applicationClock))) {
            throw new LegalException(AGE_REQUIREMENT_NOT_MET);
        }
    }
}
