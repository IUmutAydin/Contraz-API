package com.founder.userservice.service.legal;

import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import com.founder.userservice.dto.request.legal.LegalDocumentAcceptanceRequest;
import com.founder.userservice.dto.response.legal.LegalAcceptanceStatusResponse;
import com.founder.userservice.entity.legal.LegalAcceptance;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import com.founder.userservice.entity.user.User;
import com.founder.userservice.exception.error.legal.LegalException;
import com.founder.userservice.exception.error.user.UserException;
import com.founder.userservice.repository.legal.LegalAcceptanceRepository;
import com.founder.userservice.repository.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Objects;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.LEGAL_ACCEPTANCE_REQUIRED;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.LEGAL_DOCUMENTS_UNAVAILABLE;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.LEGAL_DOCUMENT_VERSION_MISMATCH;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.USER_NOT_FOUND;

@Service
@RequiredArgsConstructor
public class LegalAcceptanceService {

    private final LegalDocumentCatalogService documentCatalogService;
    private final LegalAcceptanceRepository legalAcceptanceRepository;
    private final UserRepository userRepository;
    private final Clock applicationClock;

    @Transactional(readOnly = true)
    public List<LegalAcceptanceStatusResponse> getCurrentStatus(Integer userId) {
        if (!userRepository.existsById(userId)) {
            throw new UserException(USER_NOT_FOUND);
        }

        return documentCatalogService.documentsForRegistration().stream()
                .map(document -> legalAcceptanceRepository.findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                                userId,
                                document.documentKey(),
                                document.version(),
                                document.locale())
                        .map(acceptance -> toStatus(document, true, acceptance.getAcceptedAt()))
                        .orElseGet(() -> toStatus(document, false, null)))
                .toList();
    }

    @Transactional
    public void acceptCurrentDocuments(Integer userId, LegalAcceptanceRequest request) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new UserException(USER_NOT_FOUND));
        recordAcceptedDocuments(user, validateCurrentAcceptance(request));
    }

    public List<CurrentLegalDocument> validateRegistrationAcceptance(LegalAcceptanceRequest request) {
        if (documentCatalogService.isAcceptanceRequiredForRegistration()) {
            return validateCurrentAcceptance(request);
        }
        if (request == null || request.documents() == null || request.documents().isEmpty()) {
            return List.of();
        }
        try {
            return validateCurrentAcceptance(request);
        } catch (LegalException exception) {
            if (exception.getErrorCode() == LEGAL_ACCEPTANCE_REQUIRED
                    || exception.getErrorCode() == LEGAL_DOCUMENT_VERSION_MISMATCH
                    || exception.getErrorCode() == LEGAL_DOCUMENTS_UNAVAILABLE) {
                return List.of();
            }
            throw exception;
        }
    }

    public List<CurrentLegalDocument> validateCurrentAcceptance(LegalAcceptanceRequest request) {
        if (request == null || request.documents() == null || request.documents().isEmpty()) {
            throw new LegalException(LEGAL_ACCEPTANCE_REQUIRED);
        }

        var submittedByKey = new EnumMap<LegalDocumentKey, LegalDocumentAcceptanceRequest>(LegalDocumentKey.class);
        for (var submitted : request.documents()) {
            if (submitted == null || submitted.documentKey() == null
                    || submittedByKey.putIfAbsent(submitted.documentKey(), submitted) != null) {
                throw new LegalException(LEGAL_ACCEPTANCE_REQUIRED);
            }
        }

        var currentDocuments = documentCatalogService.currentDocuments();
        if (submittedByKey.size() != currentDocuments.size()) {
            throw new LegalException(LEGAL_ACCEPTANCE_REQUIRED);
        }

        for (var current : currentDocuments) {
            var submitted = submittedByKey.get(current.documentKey());
            if (submitted == null) {
                throw new LegalException(LEGAL_ACCEPTANCE_REQUIRED);
            }
            if (!Objects.equals(current.version(), submitted.version())
                    || !Objects.equals(current.locale(), submitted.locale())) {
                throw new LegalException(LEGAL_DOCUMENT_VERSION_MISMATCH);
            }
        }
        return currentDocuments;
    }

    public void recordAcceptedDocuments(User user, List<CurrentLegalDocument> documents) {
        for (var document : documents) {
            boolean alreadyAccepted = legalAcceptanceRepository
                    .findByUser_IdAndDocumentKeyAndDocumentVersionAndLocale(
                            user.getId(),
                            document.documentKey(),
                            document.version(),
                            document.locale())
                    .isPresent();
            if (!alreadyAccepted) {
                legalAcceptanceRepository.save(LegalAcceptance.builder()
                        .user(user)
                        .documentKey(document.documentKey())
                        .documentVersion(document.version())
                        .locale(document.locale())
                        .acceptedAt(applicationClock.instant())
                        .build());
            }
        }
    }

    private LegalAcceptanceStatusResponse toStatus(
            CurrentLegalDocument document,
            boolean accepted,
            java.time.Instant acceptedAt) {
        return new LegalAcceptanceStatusResponse(
                document.documentKey(),
                document.version(),
                document.url(),
                document.locale(),
                document.effectiveAt(),
                accepted,
                acceptedAt
        );
    }
}
