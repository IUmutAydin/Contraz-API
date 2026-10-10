package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.request.authentication.OAuthSignInRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.mapper.oauth.OAuthCredentialMapper;
import com.founder.userservice.service.oauth.OAuthAccountService;
import com.founder.userservice.service.oauth.OAuthAuthenticationService;
import com.founder.userservice.service.oauth.OAuthProviderVerifier;
import com.founder.userservice.service.oauth.OAuthTokenCredential;
import com.founder.userservice.service.oauth.VerifiedOAuthIdentity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthAuthenticationServiceTest {

    private static final String TOKEN = "provider-token";
    private static final String NONCE = "provider-request-nonce";

    @Mock
    private OAuthCredentialMapper credentialMapper;
    @Mock
    private OAuthAccountService accountService;
    @Mock
    private OAuthProviderVerifier googleVerifier;
    @Mock
    private OAuthProviderVerifier appleVerifier;

    private OAuthAuthenticationService authenticationService;

    @BeforeEach
    void setUp() {
        Mockito.lenient().when(googleVerifier.provider()).thenReturn(OAuthProvider.GOOGLE);
        Mockito.lenient().when(appleVerifier.provider()).thenReturn(OAuthProvider.APPLE);
        authenticationService = new OAuthAuthenticationService(
                List.of(googleVerifier, appleVerifier), credentialMapper, accountService);
    }

    @Test
    void signIn_verifiesCredentialThenAuthenticatesIdentity() {
        var request = new OAuthSignInRequest(OAuthProvider.GOOGLE, TOKEN, NONCE, null);
        var credential = new OAuthTokenCredential(OAuthProvider.GOOGLE, TOKEN, NONCE, null);
        var identity = new VerifiedOAuthIdentity(OAuthProvider.GOOGLE, "google-sub", "person@example.com", true);
        var response = new AuthenticationResponse("jwt", "refresh", List.of("USER"));
        when(credentialMapper.toCredential(request)).thenReturn(credential);
        when(googleVerifier.verify(credential)).thenReturn(identity);
        when(accountService.authenticate(identity)).thenReturn(response);

        var result = authenticationService.signIn(request);

        assertThat(result).isEqualTo(response);
        verify(googleVerifier).verify(credential);
        verify(accountService).authenticate(identity);
    }

    @Test
    void completeOnboarding_verifiesCredentialThenDelegatesIdentityAndRequest() {
        var request = new OAuthOnboardingRequest(OAuthProvider.APPLE, TOKEN, NONCE, "code",
                "Jane", "Doe", "jane_doe", LocalDate.of(1995, 5, 15));
        var credential = new OAuthTokenCredential(OAuthProvider.APPLE, TOKEN, NONCE, "code");
        var identity = new VerifiedOAuthIdentity(OAuthProvider.APPLE, "apple-sub", null, false);
        var response = new AuthenticationResponse("jwt", "refresh", List.of("USER"));
        when(credentialMapper.toCredential(request)).thenReturn(credential);
        when(appleVerifier.verify(credential)).thenReturn(identity);
        when(accountService.completeOnboarding(identity, request)).thenReturn(response);

        var result = authenticationService.completeOnboarding(request);

        assertThat(result).isEqualTo(response);
        verify(appleVerifier).verify(credential);
        verify(accountService).completeOnboarding(identity, request);
    }

    @Test
    void verify_providerWithoutVerifier_rejectsToken() {
        var service = new OAuthAuthenticationService(List.of(), credentialMapper, accountService);
        var credential = new OAuthTokenCredential(OAuthProvider.GOOGLE, TOKEN, NONCE, null);

        assertInvalidProviderToken(() -> service.verify(credential));
    }

    @Test
    void verify_verifierReturnsDifferentProvider_rejectsIdentity() {
        var credential = new OAuthTokenCredential(OAuthProvider.GOOGLE, TOKEN, NONCE, null);
        when(googleVerifier.verify(credential))
                .thenReturn(new VerifiedOAuthIdentity(OAuthProvider.APPLE, "subject", null, false));

        assertInvalidProviderToken(() -> authenticationService.verify(credential));
        verify(accountService, never()).authenticate(org.mockito.ArgumentMatchers.any());
    }

    private void assertInvalidProviderToken(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.PROVIDER_TOKEN_INVALID);
    }
}
