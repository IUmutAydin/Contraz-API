package com.founder.userservice.unit.service.legal;

import com.founder.userservice.config.LegalDocumentProperties;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.legal.CurrentLegalDocument;
import com.founder.userservice.service.legal.LegalDocumentCatalogService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LegalDocumentCatalogServiceTest {

    @Test
    void currentDocuments_returnsNormalizedCurrentDocumentMetadata() {
        var properties = configuredProperties();
        properties.getTermsOfService().setVersion(" terms-v1 ");
        properties.getTermsOfService().setLocale("tr-tr");

        var documents = new LegalDocumentCatalogService(properties).currentDocuments();

        assertThat(documents).containsExactly(
                new CurrentLegalDocument(
                        LegalDocumentKey.TERMS_OF_SERVICE,
                        "terms-v1",
                        "https://example.test/terms",
                        "tr-TR",
                        LocalDate.of(2026, 10, 1)),
                new CurrentLegalDocument(
                        LegalDocumentKey.COMMUNITY_GUIDELINES,
                        "guidelines-v1",
                        "https://example.test/guidelines",
                        "tr-TR",
                        LocalDate.of(2026, 10, 1))
        );
    }

    @Test
    void currentDocuments_failsClosedWhenRequiredMetadataIsMissing() {
        var properties = configuredProperties();
        properties.getCommunityGuidelines().setUrl(" ");

        assertUnavailable(properties);
    }

    @Test
    void currentDocuments_rejectsNonHttpsDocumentLinks() {
        var properties = configuredProperties();
        properties.getTermsOfService().setUrl("http://example.test/terms");

        assertUnavailable(properties);
    }

    @Test
    void currentDocuments_rejectsInvalidEffectiveDate() {
        var properties = configuredProperties();
        properties.getTermsOfService().setEffectiveAt("not-a-date");

        assertUnavailable(properties);
    }

    private LegalDocumentProperties configuredProperties() {
        var properties = new LegalDocumentProperties();
        properties.getTermsOfService().setVersion("terms-v1");
        properties.getTermsOfService().setUrl("https://example.test/terms");
        properties.getTermsOfService().setLocale("tr-TR");
        properties.getTermsOfService().setEffectiveAt("2026-10-01");
        properties.getCommunityGuidelines().setVersion("guidelines-v1");
        properties.getCommunityGuidelines().setUrl("https://example.test/guidelines");
        properties.getCommunityGuidelines().setLocale("tr-TR");
        properties.getCommunityGuidelines().setEffectiveAt("2026-10-01");
        return properties;
    }

    private void assertUnavailable(LegalDocumentProperties properties) {
        assertThatThrownBy(() -> new LegalDocumentCatalogService(properties).currentDocuments())
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.LEGAL_DOCUMENTS_UNAVAILABLE);
    }
}
