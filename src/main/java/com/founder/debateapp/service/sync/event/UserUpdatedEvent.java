package com.founder.debateapp.service.sync.event;

import java.time.LocalDate;

public record UserUpdatedEvent(
        Integer userId,
        String firstName,
        String lastName,
        String userName,
        String email,
        LocalDate birthDate,
        boolean enabled
) {}
