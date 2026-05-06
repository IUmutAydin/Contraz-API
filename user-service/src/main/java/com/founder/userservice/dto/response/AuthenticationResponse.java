package com.founder.userservice.dto.response;

import lombok.Builder;

@Builder
public record AuthenticationResponse(
        String token,
        Integer userId,
        String email,
        String firstName,
        String lastName
) {}
