package com.founder.userservice.service.legal;

import com.founder.userservice.entity.legal.LegalDocumentKey;

import java.time.LocalDate;

public record CurrentLegalDocument(
        LegalDocumentKey documentKey,
        String version,
        String url,
        String locale,
        LocalDate effectiveAt
) {
}
