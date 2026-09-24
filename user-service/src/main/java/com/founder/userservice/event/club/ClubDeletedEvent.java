package com.founder.userservice.event.club;

import lombok.Builder;

@Builder
public record ClubDeletedEvent(Integer clubId) {}
