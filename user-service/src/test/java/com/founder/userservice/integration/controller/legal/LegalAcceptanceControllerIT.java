package com.founder.userservice.integration.controller.legal;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import com.founder.userservice.dto.request.legal.LegalDocumentAcceptanceRequest;
import com.founder.userservice.entity.legal.LegalDocumentKey;
import com.founder.userservice.repository.legal.LegalAcceptanceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LegalAcceptanceControllerIT extends BaseIT {

    @Autowired
    private LegalAcceptanceRepository legalAcceptanceRepository;

    @Test
    void currentDocuments_returnsConfiguredTermsAndGuidelines() throws Exception {
        mockMvc.perform(get("/auth/legal-documents/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentKey").value("TERMS_OF_SERVICE"))
                .andExpect(jsonPath("$[0].version").value("terms-test-v1"))
                .andExpect(jsonPath("$[0].url").value("https://docs.example.test/terms"))
                .andExpect(jsonPath("$[1].documentKey").value("COMMUNITY_GUIDELINES"))
                .andExpect(jsonPath("$[1].version").value("guidelines-test-v1"));
    }

    @Test
    void currentStatusAndAcceptance_arePersistedAndIdempotent() throws Exception {
        var user = saveUser("legal-user@example.com", "Legal", "User");

        mockMvc.perform(get("/user/me/legal-acceptances")
                        .headers(gatewayHeaders(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accepted").value(false))
                .andExpect(jsonPath("$[0].acceptedAt").doesNotExist());

        var request = currentLegalAcceptanceRequest();
        mockMvc.perform(post("/user/me/legal-acceptances")
                        .headers(gatewayHeaders(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/user/me/legal-acceptances")
                        .headers(gatewayHeaders(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/user/me/legal-acceptances")
                        .headers(gatewayHeaders(user.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accepted").value(true))
                .andExpect(jsonPath("$[0].acceptedAt").isNotEmpty())
                .andExpect(jsonPath("$[1].accepted").value(true))
                .andExpect(jsonPath("$[1].acceptedAt").isNotEmpty());

        assertThat(legalAcceptanceRepository.findAllByUser_IdOrderByAcceptedAtDesc(user.getId()))
                .hasSize(2);
    }

    @Test
    void acceptDocuments_withStaleVersionReturns409WithoutPersistence() throws Exception {
        var user = saveUser("stale-legal-user@example.com", "Stale", "Legal");
        var request = new LegalAcceptanceRequest(List.of(
                new LegalDocumentAcceptanceRequest(LegalDocumentKey.TERMS_OF_SERVICE, "old-terms-v1", "tr-TR"),
                new LegalDocumentAcceptanceRequest(
                        LegalDocumentKey.COMMUNITY_GUIDELINES, "guidelines-test-v1", "tr-TR")
        ));

        mockMvc.perform(post("/user/me/legal-acceptances")
                        .headers(gatewayHeaders(user.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LEGAL_DOCUMENT_VERSION_MISMATCH"));

        assertThat(legalAcceptanceRepository.findAllByUser_IdOrderByAcceptedAtDesc(user.getId()))
                .isEmpty();
    }

    private org.springframework.http.HttpHeaders gatewayHeaders(Integer userId) {
        var headers = new org.springframework.http.HttpHeaders();
        headers.add("X-Gateway-Secret", "test-gateway-secret");
        headers.add("X-User-Id", userId.toString());
        headers.add("X-User-Roles", "USER");
        return headers;
    }
}
