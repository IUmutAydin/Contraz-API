package com.founder.userservice.integration.controller.oauth;

import com.founder.userservice.config.BaseIT;
import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.request.authentication.OAuthSignInRequest;
import com.founder.userservice.dto.request.user.DeleteAccountRequest;
import com.founder.userservice.dto.request.user.OAuthDeletionProof;
import com.founder.userservice.entity.oauth.OAuthIdentity;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.entity.oauth.OAuthRevocationTokenType;
import com.founder.userservice.repository.oauth.OAuthIdentityRepository;
import com.founder.userservice.repository.oauth.OAuthRevocationJobRepository;
import com.founder.userservice.repository.legal.LegalAcceptanceRepository;
import com.founder.userservice.service.oauth.AppleOAuthProviderTokenClient;
import com.founder.userservice.service.oauth.GoogleOAuthProviderTokenClient;
import com.founder.userservice.service.oauth.JwksTokenVerifier;
import com.founder.userservice.service.oauth.OAuthRevocationCipher;
import com.founder.userservice.service.oauth.OAuthTokenExchangeResult;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = {
        "app.oauth.revocation.encryption-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.oauth.revocation.retry-interval-ms=3600000"
})
class OAuthAuthenticationControllerIT extends BaseIT {

    private static final String IDENTITY_TOKEN = "test-provider-identity-token";
    private static final String NONCE = "test-nonce-value-at-least-16";
    private static final String SUBJECT = "provider-subject-001";

    @Autowired
    private OAuthIdentityRepository oauthIdentityRepository;
    @Autowired
    private OAuthRevocationJobRepository revocationJobRepository;
    @Autowired
    private LegalAcceptanceRepository legalAcceptanceRepository;
    @Autowired
    private OAuthRevocationCipher revocationCipher;

    @MockitoBean
    private JwksTokenVerifier tokenVerifier;
    @MockitoBean
    private GoogleOAuthProviderTokenClient googleTokenClient;

    @Test
    void signIn_unknownVerifiedIdentityReturnsOnboardingRequired() throws Exception {
        stubProviderIdentity(SUBJECT, "oauth@example.com", true);
        var request = new OAuthSignInRequest(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, null);

        mockMvc.perform(post("/auth/oauth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING_ONBOARDING"));

        assertThat(userRepository.findByEmail("oauth@example.com")).isEmpty();
        assertThat(oauthIdentityRepository.findAll()).isEmpty();
    }

    @Test
    void signIn_existingProviderIdentityCreatesSession() throws Exception {
        var user = saveUser("linked@example.com", "Linked", "User");
        oauthIdentityRepository.save(OAuthIdentity.builder()
                .user(user)
                .provider(OAuthProvider.GOOGLE)
                .subject(SUBJECT)
                .build());
        stubProviderIdentity(SUBJECT, "linked@example.com", true);

        mockMvc.perform(post("/auth/oauth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(new OAuthSignInRequest(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.roles[0]").value("USER"));

        assertThat(userRepository.findById(user.getId())).isPresent();
    }

    @Test
    void onboarding_createsUserProfileOAuthIdentityOutboxAndTokenPair() throws Exception {
        stubProviderIdentity(SUBJECT, "new-oauth@example.com", true);
        var request = onboardingRequest();

        mockMvc.perform(post("/auth/oauth/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.roles[0]").value("USER"));

        var user = userRepository.findByEmail("new-oauth@example.com").orElseThrow();
        assertThat(user.isEnabled()).isTrue();
        assertThat(user.getPassword()).isNull();
        assertThat(user.getAccountStatus().name()).isEqualTo("ACTIVE");
        assertThat(user.getProfile()).isNotNull();
        assertThat(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, SUBJECT)).isPresent();
        assertThat(legalAcceptanceRepository.findAllByUser_IdOrderByAcceptedAtDesc(user.getId()))
                .hasSize(2);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ?", Integer.class, user.getId().toString()))
                .isEqualTo(1);
    }

    @Test
    void onboarding_sameProviderIdentityIsIdempotent() throws Exception {
        stubProviderIdentity(SUBJECT, "new-oauth@example.com", true);
        var request = onboardingRequest();

        mockMvc.perform(post("/auth/oauth/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());
        var firstUser = userRepository.findByEmail("new-oauth@example.com").orElseThrow();

        mockMvc.perform(post("/auth/oauth/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isOk());

        assertThat(userRepository.findAll()).hasSize(1);
        assertThat(oauthIdentityRepository.findAll()).hasSize(1);
        assertThat(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, SUBJECT)
                .orElseThrow().getUser().getId()).isEqualTo(firstUser.getId());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ?", Integer.class, firstUser.getId().toString()))
                .isEqualTo(1);
    }

    @Test
    void onboarding_unverifiedEmailReturnsUnauthorizedWithoutCreatingAccount() throws Exception {
        stubProviderIdentity(SUBJECT, "unverified@example.com", false);

        mockMvc.perform(post("/auth/oauth/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(onboardingRequest())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PROVIDER_EMAIL_UNVERIFIED"));

        assertThat(userRepository.findByEmail("unverified@example.com")).isEmpty();
        assertThat(oauthIdentityRepository.findAll()).isEmpty();
    }

    @Test
    void onboarding_underageUserReturns403WithoutCreatingAccountOrIdentity() throws Exception {
        stubProviderIdentity(SUBJECT, "underage-oauth@example.com", true);
        var request = new OAuthOnboardingRequest(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, null,
                "Underage", "OAuth", "underage_oauth", LocalDate.now().minusYears(18).plusDays(1),
                currentLegalAcceptanceRequest());

        mockMvc.perform(post("/auth/oauth/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AGE_REQUIREMENT_NOT_MET"));

        assertThat(userRepository.findByEmail("underage-oauth@example.com")).isEmpty();
        assertThat(oauthIdentityRepository.findAll()).isEmpty();
        assertThat(legalAcceptanceRepository.findAll()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Integer.class)).isZero();
    }

    @Test
    void onboarding_withoutLegalAcceptanceReturns428WithoutCreatingAccount() throws Exception {
        stubProviderIdentity(SUBJECT, "missing-consent@example.com", true);
        var request = new OAuthOnboardingRequest(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, null,
                "No", "Consent", "no_consent", LocalDate.of(1995, 5, 15));

        mockMvc.perform(post("/auth/oauth/onboarding")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isPreconditionRequired())
                .andExpect(jsonPath("$.code").value("LEGAL_ACCEPTANCE_REQUIRED"));

        assertThat(userRepository.findByEmail("missing-consent@example.com")).isEmpty();
        assertThat(oauthIdentityRepository.findAll()).isEmpty();
        assertThat(legalAcceptanceRepository.findAll()).isEmpty();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM outbox_events", Integer.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM refresh_tokens", Integer.class)).isZero();
    }

    @Test
    void signIn_invalidRequestIsRejectedBeforeProviderVerification() throws Exception {
        var request = new OAuthSignInRequest(OAuthProvider.GOOGLE, IDENTITY_TOKEN, "short", null);

        mockMvc.perform(post("/auth/oauth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isBadRequest());

        verify(tokenVerifier, never()).verify(eq(OAuthProvider.GOOGLE), anyString(), anyString(), anyList());
    }

    @Test
    void deleteAccount_oauthProofQueuesEncryptedRevocationAndDeletesLocalAccount() throws Exception {
        var user = saveUser("delete-oauth@example.com", "Delete", "OAuth");
        oauthIdentityRepository.save(OAuthIdentity.builder()
                .user(user)
                .provider(OAuthProvider.GOOGLE)
                .subject(SUBJECT)
                .build());
        stubProviderIdentity(SUBJECT, "delete-oauth@example.com", true);
        stubExchangedProviderIdentity(SUBJECT, "delete-oauth@example.com", true);
        when(googleTokenClient.provider()).thenReturn(OAuthProvider.GOOGLE);
        when(googleTokenClient.exchangeAuthorizationCode("fresh-authorization-code"))
                .thenReturn(new OAuthTokenExchangeResult(OAuthProvider.GOOGLE, "exchanged-identity-token",
                        "provider-refresh-token", "provider-access-token"));
        var request = new DeleteAccountRequest(null,
                new OAuthDeletionProof(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, "fresh-authorization-code"));

        mockMvc.perform(delete("/user/me")
                        .header("X-Gateway-Secret", "test-gateway-secret")
                        .header("X-User-Id", user.getId().toString())
                        .header("X-User-Roles", "USER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(toJson(request)))
                .andExpect(status().isNoContent());

        assertThat(userRepository.findById(user.getId())).isEmpty();
        assertThat(oauthIdentityRepository.findByProviderAndSubject(OAuthProvider.GOOGLE, SUBJECT)).isEmpty();
        assertThat(revocationJobRepository.findAll()).hasSize(1);
        var job = revocationJobRepository.findAll().getFirst();
        assertThat(job.getProvider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(job.getTokenType()).isEqualTo(OAuthRevocationTokenType.REFRESH_TOKEN);
        assertThat(revocationCipher.decrypt(job.getTokenCiphertext())).isEqualTo("provider-refresh-token");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE aggregateid = ? AND payload_type LIKE '%UserDeletedEvent%'",
                Integer.class, user.getId().toString())).isEqualTo(1);
        verify(tokenVerifier).verifyExchangedToken(
                eq(OAuthProvider.GOOGLE), eq("exchanged-identity-token"), anyList());
        verify(googleTokenClient, never()).revoke(anyString(), anyString());
    }

    @Test
    void revocationRepository_onlyClaimsDueUnexpiredAndUnleasedOrLeaseExpiredJobs() {
        var now = Instant.now();
        var firstReady = saveRevocationJob(now.minusSeconds(30), now.plusSeconds(3600), null);
        var expiredLease = saveRevocationJob(now.minusSeconds(20), now.plusSeconds(3600), now.minusSeconds(1));
        saveRevocationJob(now.plusSeconds(30), now.plusSeconds(3600), null);
        saveRevocationJob(now.minusSeconds(15), now.minusSeconds(1), null);
        saveRevocationJob(now.minusSeconds(10), now.plusSeconds(3600), now.plusSeconds(30));

        var claimed = revocationJobRepository.findReadyForLease(now, 10);

        assertThat(claimed).extracting(OAuthRevocationJob::getId)
                .containsExactly(firstReady.getId(), expiredLease.getId());
    }

    private OAuthOnboardingRequest onboardingRequest() {
        return new OAuthOnboardingRequest(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, null,
                "New", "OAuth", "new_oauth_user", LocalDate.of(1995, 5, 15),
                currentLegalAcceptanceRequest());
    }

    private OAuthRevocationJob saveRevocationJob(Instant nextAttemptAt, Instant expiresAt, Instant leaseUntil) {
        return revocationJobRepository.save(OAuthRevocationJob.builder()
                .provider(OAuthProvider.GOOGLE)
                .tokenCiphertext("encrypted-token")
                .tokenType(OAuthRevocationTokenType.REFRESH_TOKEN)
                .nextAttemptAt(nextAttemptAt)
                .expiresAt(expiresAt)
                .leaseUntil(leaseUntil)
                .build());
    }

    private void stubProviderIdentity(String subject, String email, Object emailVerified) {
        var claims = providerClaims(subject, email, emailVerified);
        when(tokenVerifier.verify(eq(OAuthProvider.GOOGLE), anyString(), anyString(), anyList()))
                .thenReturn(claims);
    }

    private void stubExchangedProviderIdentity(String subject, String email, Object emailVerified) {
        var claims = providerClaims(subject, email, emailVerified);
        when(tokenVerifier.verifyExchangedToken(
                eq(OAuthProvider.GOOGLE), anyString(), anyList())).thenReturn(claims);
    }

    private Claims providerClaims(String subject, String email, Object emailVerified) {
        var claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(subject);
        when(claims.get("email", String.class)).thenReturn(email);
        when(claims.get("email_verified")).thenReturn(emailVerified);
        return claims;
    }
}
