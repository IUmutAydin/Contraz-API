package com.founder.userservice.dto.request;

import java.time.LocalDate;

public record UserPatchRequest(
        String firstName,
        String lastName,
        String userName,
        LocalDate birthDate
) {}
