package com.founder.userservice.service.legal;

import com.founder.userservice.config.LegalDocumentProperties;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import com.founder.userservice.exception.error.legal.LegalException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.LEGAL_DOCUMENTS_UNAVAILABLE;

@Service
@RequiredArgsConstructor
public class LegalDocumentCatalogService {

    private final LegalDocumentProperties properties;

    public boolean isAcceptanceRequiredForRegistration() {
        return properties.isRequireAcceptanceForRegistration();
    }

    public List<CurrentLegalDocument> currentDocuments() {
        return List.of(
                toCurrentDocument(LegalDocumentKey.TERMS_OF_SERVICE, properties.getTermsOfService()),
                toCurrentDocument(LegalDocumentKey.COMMUNITY_GUIDELINES, properties.getCommunityGuidelines())
        );
    }

    public List<CurrentLegalDocument> documentsForRegistration() {
        try {
            return currentDocuments();
        } catch (LegalException exception) {
            if (!properties.isRequireAcceptanceForRegistration()
                    && exception.getErrorCode() == LEGAL_DOCUMENTS_UNAVAILABLE) {
                return List.of();
            }
            throw exception;
        }
    }

    private CurrentLegalDocument toCurrentDocument(
            LegalDocumentKey documentKey,
            LegalDocumentProperties.Document document) {
        if (document == null
                || isBlank(document.getVersion())
                || document.getVersion().trim().length() > 100
                || isBlank(document.getUrl())
                || isBlank(document.getLocale())
                || document.getLocale().trim().length() > 20
                || isBlank(document.getEffectiveAt())) {
            throw new LegalException(LEGAL_DOCUMENTS_UNAVAILABLE);
        }

        URI uri;
        LocalDate effectiveAt;
        Locale locale = Locale.forLanguageTag(document.getLocale().trim());
        try {
            uri = URI.create(document.getUrl().trim());
            effectiveAt = LocalDate.parse(document.getEffectiveAt().trim());
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            throw new LegalException(LEGAL_DOCUMENTS_UNAVAILABLE);
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || uri.getHost() == null
                || locale.getLanguage().isBlank()
                || "und".equalsIgnoreCase(locale.toLanguageTag())) {
            throw new LegalException(LEGAL_DOCUMENTS_UNAVAILABLE);
        }

        return new CurrentLegalDocument(
                documentKey,
                document.getVersion().trim(),
                uri.toASCIIString(),
                locale.toLanguageTag(),
                effectiveAt
        );
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
