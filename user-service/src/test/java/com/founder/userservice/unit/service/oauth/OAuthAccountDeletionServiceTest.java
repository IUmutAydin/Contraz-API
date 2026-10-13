package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.dto.request.user.DeleteAccountRequest;
import com.founder.userservice.dto.request.user.OAuthDeletionProof;
import com.founder.userservice.entity.oauth.OAuthIdentity;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.entity.oauth.OAuthRevocationJob;
import com.founder.userservice.entity.oauth.OAuthRevocationTokenType;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.repository.oauth.OAuthIdentityRepository;
import com.founder.userservice.service.oauth.OAuthAccountDeletionService;
import com.founder.userservice.service.oauth.OAuthAuthenticationService;
import com.founder.userservice.service.oauth.OAuthProviderTokenClient;
import com.founder.userservice.service.oauth.OAuthRevocationCipher;
import com.founder.userservice.service.oauth.OAuthTokenCredential;
import com.founder.userservice.service.oauth.OAuthTokenExchangeResult;
import com.founder.userservice.service.oauth.VerifiedOAuthIdentity;
import com.founder.userservice.service.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthAccountDeletionServiceTest {

    private static final Integer USER_ID = 13;
    private static final String IDENTITY_TOKEN = "fresh-identity-token";
    private static final String NONCE = "deletion-nonce-at-least-16";
    private static final String AUTHORIZATION_CODE = "fresh-auth-code";

    @Mock
    private UserService userService;
    @Mock
    private OAuthAuthenticationService authenticationService;
    @Mock
    private OAuthIdentityRepository oauthIdentityRepository;
    @Mock
    private OAuthProviderTokenClient tokenClient;
    @Mock
    private OAuthRevocationCipher revocationCipher;

    private OAuthAccountDeletionService deletionService;
    private VerifiedOAuthIdentity linkedIdentity;

    @BeforeEach
    void setUp() {
        deletionService = new OAuthAccountDeletionService(userService, authenticationService,
                oauthIdentityRepository, List.of(tokenClient), revocationCipher);
        linkedIdentity = new VerifiedOAuthIdentity(OAuthProvider.GOOGLE,
                "google-subject", "person@example.com", true);
        Mockito.lenient().when(tokenClient.provider()).thenReturn(OAuthProvider.GOOGLE);
    }

    @Test
    void deletePermanently_passwordProofUsesExistingPasswordDeletionPath() {
        deletionService.deletePermanently(USER_ID, new DeleteAccountRequest("Password123!"));

        verify(userService).deletePermanently(USER_ID, "Password123!");
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
        verify(authenticationService, never()).verify(any());
    }

    @Test
    void deletePermanently_withoutPasswordOrOAuthProof_requiresFreshProof() {
        assertAuthenticationError(() -> deletionService.deletePermanently(USER_ID, new DeleteAccountRequest(null)),
                BusinessErrorCodes.OAUTH_DELETION_PROOF_REQUIRED);
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
    }

    @Test
    void deletePermanently_validProofQueuesEncryptedRefreshTokenAndDeletesLocally() {
        var proof = proof();
        when(authenticationService.verify(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
        when(authenticationService.verifyExchangedToken(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
        when(oauthIdentityRepository.findByProviderAndSubjectAndUser_Id(
                OAuthProvider.GOOGLE, "google-subject", USER_ID))
                .thenReturn(Optional.of(OAuthIdentity.builder().provider(OAuthProvider.GOOGLE)
                        .subject("google-subject").build()));
        when(tokenClient.exchangeAuthorizationCode(AUTHORIZATION_CODE))
                .thenReturn(new OAuthTokenExchangeResult(OAuthProvider.GOOGLE, "exchanged-identity-token",
                        "provider-refresh-token", "provider-access-token"));
        when(revocationCipher.encrypt("provider-refresh-token")).thenReturn("encrypted-refresh-token");

        deletionService.deletePermanently(USER_ID, new DeleteAccountRequest(null, proof));

        var jobCaptor = ArgumentCaptor.forClass(OAuthRevocationJob.class);
        verify(userService).deletePermanentlyWithOAuth(org.mockito.ArgumentMatchers.eq(USER_ID), jobCaptor.capture());
        var job = jobCaptor.getValue();
        assertThat(job.getProvider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(job.getTokenCiphertext()).isEqualTo("encrypted-refresh-token");
        assertThat(job.getTokenType()).isEqualTo(OAuthRevocationTokenType.REFRESH_TOKEN);
        assertThat(job.getNextAttemptAt()).isBeforeOrEqualTo(Instant.now());
        assertThat(job.getExpiresAt()).isAfter(Instant.now()).isBeforeOrEqualTo(Instant.now().plusSeconds(86400));
        verify(tokenClient).exchangeAuthorizationCode(AUTHORIZATION_CODE);
        var exchangedCredentialCaptor = ArgumentCaptor.forClass(OAuthTokenCredential.class);
        verify(authenticationService).verifyExchangedToken(exchangedCredentialCaptor.capture());
        assertThat(exchangedCredentialCaptor.getValue().identityToken()).isEqualTo("exchanged-identity-token");
        assertThat(exchangedCredentialCaptor.getValue().rawNonce()).isNull();
        verify(revocationCipher).encrypt("provider-refresh-token");
    }

    @Test
    void deletePermanently_usesAccessTokenWhenProviderDoesNotReturnRefreshToken() {
        configureValidProof();
        when(tokenClient.exchangeAuthorizationCode(AUTHORIZATION_CODE))
                .thenReturn(new OAuthTokenExchangeResult(OAuthProvider.GOOGLE, "exchanged-identity-token", null,
                        "provider-access-token"));
        when(revocationCipher.encrypt("provider-access-token")).thenReturn("encrypted-access-token");

        deletionService.deletePermanently(USER_ID, new DeleteAccountRequest(null, proof()));

        verify(userService).deletePermanentlyWithOAuth(org.mockito.ArgumentMatchers.eq(USER_ID),
                org.mockito.ArgumentMatchers.argThat(job -> job.getTokenType() == OAuthRevocationTokenType.ACCESS_TOKEN
                        && job.getTokenCiphertext().equals("encrypted-access-token")));
    }

    @Test
    void deletePermanently_identityNotLinkedToCurrentUserRejectsBeforeCodeExchange() {
        when(authenticationService.verify(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
        when(oauthIdentityRepository.findByProviderAndSubjectAndUser_Id(
                OAuthProvider.GOOGLE, "google-subject", USER_ID)).thenReturn(Optional.empty());

        assertAuthenticationError(() -> deletionService.deletePermanently(USER_ID,
                new DeleteAccountRequest(null, proof())), BusinessErrorCodes.OAUTH_DELETION_IDENTITY_MISMATCH);
        verify(tokenClient, never()).exchangeAuthorizationCode(any());
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
    }

    @Test
    void deletePermanently_exchangedIdentitySubjectMismatchRejectsDeletion() {
        configureLinkedIdentity();
        when(authenticationService.verify(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
        when(authenticationService.verifyExchangedToken(any(OAuthTokenCredential.class))).thenReturn(
                new VerifiedOAuthIdentity(OAuthProvider.GOOGLE, "different-subject", "person@example.com", true));
        when(tokenClient.exchangeAuthorizationCode(AUTHORIZATION_CODE))
                .thenReturn(new OAuthTokenExchangeResult(OAuthProvider.GOOGLE, "other-identity-token",
                        "provider-refresh-token", null));

        assertAuthenticationError(() -> deletionService.deletePermanently(USER_ID,
                new DeleteAccountRequest(null, proof())), BusinessErrorCodes.OAUTH_DELETION_IDENTITY_MISMATCH);
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
    }

    @Test
    void deletePermanently_providerExchangeWithoutRevocableTokenRejectsDeletion() {
        configureValidProof();
        when(tokenClient.exchangeAuthorizationCode(AUTHORIZATION_CODE))
                .thenReturn(new OAuthTokenExchangeResult(OAuthProvider.GOOGLE, "exchanged-identity-token", null, null));

        assertAuthenticationError(() -> deletionService.deletePermanently(USER_ID,
                new DeleteAccountRequest(null, proof())), BusinessErrorCodes.OAUTH_DELETION_PROOF_REQUIRED);
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
    }

    @Test
    void deletePermanently_providerExchangeUnavailableDeletesLocalAccountWithoutRevocationJob() {
        configureSubmittedProof();
        when(tokenClient.exchangeAuthorizationCode(AUTHORIZATION_CODE))
                .thenThrow(new OAuthProviderUnavailableException(new RuntimeException("provider unavailable")));

        deletionService.deletePermanently(USER_ID, new DeleteAccountRequest(null, proof()));

        verify(userService).deletePermanentlyWithOAuth(USER_ID);
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
    }

    @Test
    void deletePermanently_missingProviderClientFailsClosed() {
        var service = new OAuthAccountDeletionService(userService, authenticationService,
                oauthIdentityRepository, List.of(), revocationCipher);
        when(authenticationService.verify(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
        when(oauthIdentityRepository.findByProviderAndSubjectAndUser_Id(
                OAuthProvider.GOOGLE, "google-subject", USER_ID))
                .thenReturn(Optional.of(OAuthIdentity.builder().build()));

        assertAuthenticationError(() -> service.deletePermanently(USER_ID,
                new DeleteAccountRequest(null, proof())), BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
        verify(userService, never()).deletePermanentlyWithOAuth(any(), any());
    }

    private void configureValidProof() {
        configureSubmittedProof();
        when(authenticationService.verifyExchangedToken(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
    }

    private void configureSubmittedProof() {
        when(authenticationService.verify(any(OAuthTokenCredential.class))).thenReturn(linkedIdentity);
        configureLinkedIdentity();
    }

    private void configureLinkedIdentity() {
        when(oauthIdentityRepository.findByProviderAndSubjectAndUser_Id(
                OAuthProvider.GOOGLE, "google-subject", USER_ID))
                .thenReturn(Optional.of(OAuthIdentity.builder().provider(OAuthProvider.GOOGLE)
                        .subject("google-subject").build()));
    }

    private OAuthDeletionProof proof() {
        return new OAuthDeletionProof(OAuthProvider.GOOGLE, IDENTITY_TOKEN, NONCE, AUTHORIZATION_CODE);
    }

    private void assertAuthenticationError(org.assertj.core.api.ThrowableAssert.ThrowingCallable action,
                                           BusinessErrorCodes errorCode) {
        assertThatThrownBy(action)
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(errorCode);
    }
}
