package com.founder.userservice.dto.request.authentication;

import java.util.List;

public record ResendEmailRequest(
        String from,
        List<String> to,
        String subject,
        String html
) {}
