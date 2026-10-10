package com.founder.userservice.dto.response.legal;

import com.founder.userservice.entity.legal.LegalDocumentKey;

import java.time.Instant;
import java.time.LocalDate;

public record LegalAcceptanceStatusResponse(
        LegalDocumentKey documentKey,
        String version,
        String url,
        String locale,
        LocalDate effectiveAt,
        boolean accepted,
        Instant acceptedAt
) {
}
