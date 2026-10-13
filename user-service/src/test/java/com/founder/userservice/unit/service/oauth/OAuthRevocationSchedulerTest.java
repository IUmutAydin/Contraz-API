package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.entity.oauth.OAuthRevocationTokenType;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.oauth.OAuthProviderTokenClient;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import com.founder.userservice.service.oauth.OAuthRevocationCipher;
import com.founder.userservice.service.oauth.OAuthRevocationJobService;
import com.founder.userservice.service.oauth.OAuthRevocationScheduler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthRevocationSchedulerTest {

    @Mock
    private OAuthRevocationJobService jobService;
    @Mock
    private OAuthRevocationCipher revocationCipher;
    @Mock
    private OAuthProviderTokenClient googleClient;
    @Mock
    private OAuthProviderTokenClient appleClient;

    private OAuthRevocationScheduler scheduler;

    @BeforeEach
    void setUp() {
        Mockito.lenient().when(googleClient.provider()).thenReturn(OAuthProvider.GOOGLE);
        Mockito.lenient().when(appleClient.provider()).thenReturn(OAuthProvider.APPLE);
        scheduler = new OAuthRevocationScheduler(jobService, revocationCipher, List.of(googleClient, appleClient));
        ReflectionTestUtils.setField(scheduler, "batchSize", 12);
    }

    @Test
    void revokeReadyTokens_discardsExpiredClaimsBatchAndCompletesSuccessfulProviderCall() {
        var job = job(10, OAuthProvider.GOOGLE, OAuthRevocationTokenType.REFRESH_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenReturn("provider-token");

        scheduler.revokeReadyTokens();

        verify(jobService).discardExpired();
        verify(jobService).claimReadyJobs(12);
        verify(googleClient).revoke("provider-token", "refresh_token");
        verify(jobService).complete(10);
        verify(jobService, never()).retryOrDiscard(10);
        verify(jobService, never()).discard(10);
    }

    @Test
    void revokeReadyTokens_appleAccessTokenUsesAccessHint() {
        var job = job(11, OAuthProvider.APPLE, OAuthRevocationTokenType.ACCESS_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenReturn("apple-access-token");

        scheduler.revokeReadyTokens();

        verify(appleClient).revoke("apple-access-token", "access_token");
        verify(jobService).complete(11);
    }

    @Test
    void revokeReadyTokens_rateLimitRetriesJob() {
        var job = job(12, OAuthProvider.GOOGLE, OAuthRevocationTokenType.REFRESH_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenReturn("provider-token");
        doThrow(new HttpClientErrorException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS))
                .when(googleClient).revoke("provider-token", "refresh_token");

        scheduler.revokeReadyTokens();

        verify(jobService).retryOrDiscard(12);
        verify(jobService, never()).complete(12);
        verify(jobService, never()).discard(12);
    }

    @Test
    void revokeReadyTokens_permanentProviderClientErrorDiscardsJob() {
        var job = job(13, OAuthProvider.GOOGLE, OAuthRevocationTokenType.ACCESS_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenReturn("provider-token");
        doThrow(new HttpClientErrorException(org.springframework.http.HttpStatus.BAD_REQUEST))
                .when(googleClient).revoke("provider-token", "access_token");

        scheduler.revokeReadyTokens();

        verify(jobService).discard(13);
        verify(jobService, never()).retryOrDiscard(13);
        verify(jobService, never()).complete(13);
    }

    @Test
    void revokeReadyTokens_transportFailureRetriesJob() {
        var job = job(14, OAuthProvider.GOOGLE, OAuthRevocationTokenType.REFRESH_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenReturn("provider-token");
        doThrow(new RestClientException("temporary network failure"))
                .when(googleClient).revoke("provider-token", "refresh_token");

        scheduler.revokeReadyTokens();

        verify(jobService).retryOrDiscard(14);
    }

    @Test
    void revokeReadyTokens_providerUnavailableRetriesJob() {
        var job = job(15, OAuthProvider.GOOGLE, OAuthRevocationTokenType.REFRESH_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenReturn("provider-token");
        doThrow(new OAuthProviderUnavailableException(new RuntimeException("provider unavailable")))
                .when(googleClient).revoke("provider-token", "refresh_token");

        scheduler.revokeReadyTokens();

        verify(jobService).retryOrDiscard(15);
    }

    @Test
    void revokeReadyTokens_configurationOrCipherFailureDiscardsJob() {
        var job = job(16, OAuthProvider.GOOGLE, OAuthRevocationTokenType.REFRESH_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        when(revocationCipher.decrypt("encrypted-token")).thenThrow(
                new AuthenticationException(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID));

        scheduler.revokeReadyTokens();

        verify(jobService).discard(16);
        verify(jobService, never()).retryOrDiscard(anyInt());
    }

    @Test
    void revokeReadyTokens_unknownProviderClientDiscardsJob() {
        var job = job(17, OAuthProvider.APPLE, OAuthRevocationTokenType.REFRESH_TOKEN);
        when(jobService.claimReadyJobs(12)).thenReturn(List.of(job));
        var schedulerWithoutAppleClient = new OAuthRevocationScheduler(jobService, revocationCipher, List.of(googleClient));
        ReflectionTestUtils.setField(schedulerWithoutAppleClient, "batchSize", 12);

        schedulerWithoutAppleClient.revokeReadyTokens();

        verify(jobService).discard(17);
        verify(revocationCipher, never()).decrypt("encrypted-token");
    }

    private OAuthRevocationJob job(Integer id, OAuthProvider provider, OAuthRevocationTokenType tokenType) {
        return OAuthRevocationJob.builder()
                .id(id)
                .provider(provider)
                .tokenCiphertext("encrypted-token")
                .tokenType(tokenType)
                .nextAttemptAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
