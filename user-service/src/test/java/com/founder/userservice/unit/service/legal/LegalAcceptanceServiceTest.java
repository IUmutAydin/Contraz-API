package com.founder.userservice.unit.service.legal;

import com.founder.userservice.config.LegalDocumentProperties;
import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import com.founder.userservice.dto.request.legal.LegalDocumentAcceptanceRequest;
import com.founder.userservice.entity.legal.LegalAcceptance;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.repository.legal.LegalAcceptanceRepository;
import com.founder.userservice.repository.user.UserRepository;
import com.founder.userservice.service.legal.LegalAcceptanceService;
import com.founder.userservice.service.legal.LegalDocumentCatalogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LegalAcceptanceServiceTest {

    private static final Instant ACCEPTED_AT = Instant.parse("2026-10-10T09:30:00Z");

    @Mock
    private LegalAcceptanceRepository acceptanceRepository;
    @Mock
    private UserRepository userRepository;

    private LegalAcceptanceService service;

    @BeforeEach
    void setUp() {
        var properties = new LegalDocumentProperties();
        properties.getTermsOfService().setVersion("terms-v1");
        properties.getTermsOfService().setUrl("https://example.test/terms");
        properties.getTermsOfService().setLocale("tr-TR");
        properties.getTermsOfService().setEffectiveAt("2026-10-01");
        properties.getCommunityGuidelines().setVersion("guidelines-v1");
        properties.getCommunityGuidelines().setUrl("https://example.test/guidelines");
        properties.getCommunityGuidelines().setLocale("tr-TR");
        properties.getCommunityGuidelines().setEffectiveAt("2026-10-01");
        service = new LegalAcceptanceService(
                new LegalDocumentCatalogService(properties),
                acceptanceRepository,
                userRepository,
                Clock.fixed(ACCEPTED_AT, ZoneOffset.UTC));
    }

    @Test
    void validateCurrentAcceptance_acceptsExactlyTheCurrentDocuments() {
        var documents = service.validateCurrentAcceptance(validRequest());

        assertThat(documents).hasSize(2);
        assertThat(documents).extracting("documentKey")
                .containsExactly(LegalDocumentKey.TERMS_OF_SERVICE, LegalDocumentKey.COMMUNITY_GUIDELINES);
    }

    @Test
    void validateCurrentAcceptance_rejectsMissingOrDuplicateDocuments() {
        var terms = acceptance(LegalDocumentKey.TERMS_OF_SERVICE, "terms-v1");

        assertRequired(null);
        assertRequired(new LegalAcceptanceRequest(List.of(terms)));
        assertRequired(new LegalAcceptanceRequest(List.of(terms, terms)));
    }

    @Test
    void validateCurrentAcceptance_rejectsOutdatedVersionAndLocale() {
        var outdated = new LegalAcceptanceRequest(List.of(
                acceptance(LegalDocumentKey.TERMS_OF_SERVICE, "terms-old"),
                acceptance(LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-v1")));
        var wrongLocale = new LegalAcceptanceRequest(List.of(
                new LegalDocumentAcceptanceRequest(LegalDocumentKey.TERMS_OF_SERVICE, "terms-v1", "en-US"),
                acceptance(LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-v1")));

        assertVersionMismatch(outdated);
        assertVersionMismatch(wrongLocale);
    }

    @Test
    void recordAcceptedDocuments_persistsBothDocumentsAtServerClockTime() {
        var user = User.builder().id(44).build();
        when(acceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                44, LegalDocumentKey.TERMS_OF_SERVICE, "terms-v1", "tr-TR"))
                .thenReturn(Optional.empty());
        when(acceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                44, LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-v1", "tr-TR"))
                .thenReturn(Optional.empty());
        when(acceptanceRepository.save(any(LegalAcceptance.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.recordAcceptedDocuments(user, service.validateCurrentAcceptance(validRequest()));

        var captor = ArgumentCaptor.forClass(LegalAcceptance.class);
        verify(acceptanceRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(LegalAcceptance::getAcceptedAt)
                .containsOnly(ACCEPTED_AT);
        assertThat(captor.getAllValues())
                .extracting(LegalAcceptance::getUser)
                .containsOnly(user);
    }

    @Test
    void recordAcceptedDocuments_doesNotDuplicatePreviouslyAcceptedVersions() {
        var user = User.builder().id(44).build();
        when(acceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                44, LegalDocumentKey.TERMS_OF_SERVICE, "terms-v1", "tr-TR"))
                .thenReturn(Optional.of(LegalAcceptance.builder().build()));
        when(acceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                44, LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-v1", "tr-TR"))
                .thenReturn(Optional.of(LegalAcceptance.builder().build()));

        service.recordAcceptedDocuments(user, service.validateCurrentAcceptance(validRequest()));

        verify(acceptanceRepository, never()).save(any(LegalAcceptance.class));
    }

    @Test
    void getCurrentStatus_returnsAcceptedStateForEachCurrentDocument() {
        var accepted = LegalAcceptance.builder().acceptedAt(ACCEPTED_AT).build();
        when(userRepository.existsById(44)).thenReturn(true);
        when(acceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                44, LegalDocumentKey.TERMS_OF_SERVICE, "terms-v1", "tr-TR"))
                .thenReturn(Optional.of(accepted));
        when(acceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                44, LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-v1", "tr-TR"))
                .thenReturn(Optional.empty());

        var status = service.getCurrentStatus(44);

        assertThat(status).hasSize(2);
        assertThat(status.get(0).accepted()).isTrue();
        assertThat(status.get(0).acceptedAt()).isEqualTo(ACCEPTED_AT);
        assertThat(status.get(1).accepted()).isFalse();
        assertThat(status.get(1).acceptedAt()).isNull();
    }

    @Test
    void getCurrentStatus_rejectsUnknownUser() {
        when(userRepository.existsById(404)).thenReturn(false);

        assertThatThrownBy(() -> service.getCurrentStatus(404))
                .isInstanceOf(UserException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.USER_NOT_FOUND);
    }

    private LegalAcceptanceRequest validRequest() {
        return new LegalAcceptanceRequest(List.of(
                acceptance(LegalDocumentKey.TERMS_OF_SERVICE, "terms-v1"),
                acceptance(LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-v1")));
    }

    private LegalDocumentAcceptanceRequest acceptance(LegalDocumentKey key, String version) {
        return new LegalDocumentAcceptanceRequest(key, version, "tr-TR");
    }

    private void assertRequired(LegalAcceptanceRequest request) {
        assertThatThrownBy(() -> service.validateCurrentAcceptance(request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.LEGAL_ACCEPTANCE_REQUIRED);
    }

    private void assertVersionMismatch(LegalAcceptanceRequest request) {
        assertThatThrownBy(() -> service.validateCurrentAcceptance(request))
                .isInstanceOf(LegalException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.LEGAL_DOCUMENT_VERSION_MISMATCH);
    }
}
