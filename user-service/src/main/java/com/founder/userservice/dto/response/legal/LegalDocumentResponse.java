package com.founder.userservice.dto.response.legal;

import com.founder.userservice.entity.legal.LegalDocumentKey;

import java.time.LocalDate;

public record LegalDocumentResponse(
        LegalDocumentKey documentKey,
        String version,
        String url,
        String locale,
        LocalDate effectiveAt
) {
}
