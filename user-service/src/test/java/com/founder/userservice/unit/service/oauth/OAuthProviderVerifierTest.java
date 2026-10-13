package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.config.OAuthProviderProperties;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.service.oauth.AppleOAuthProviderVerifier;
import com.founder.userservice.service.oauth.GoogleOAuthProviderVerifier;
import com.founder.userservice.service.oauth.JwksTokenVerifier;
import com.founder.userservice.service.oauth.OAuthTokenCredential;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuthProviderVerifierTest {

    private static final String IDENTITY_TOKEN = "provider-identity-token";
    private static final String RAW_NONCE = "raw-provider-nonce";

    @Mock
    private JwksTokenVerifier tokenVerifier;

    private OAuthProviderProperties properties;

    @BeforeEach
    void setUp() {
        properties = new OAuthProviderProperties();
        properties.getGoogle().setAudiences(List.of("google-client"));
        properties.getApple().setAudiences(List.of("apple-client"));
    }

    @Test
    void googleVerifier_mapsBooleanVerifiedEmailClaim() {
        var claims = claims("google-subject", "google@example.com", true);
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, IDENTITY_TOKEN, RAW_NONCE, List.of("google-client")))
                .thenReturn(claims);

        var identity = new GoogleOAuthProviderVerifier(tokenVerifier, properties)
                .verify(new OAuthTokenCredential(OAuthProvider.GOOGLE, IDENTITY_TOKEN, RAW_NONCE, null));

        assertThat(identity.provider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(identity.subject()).isEqualTo("google-subject");
        assertThat(identity.email()).isEqualTo("google@example.com");
        assertThat(identity.emailVerified()).isTrue();
        verify(tokenVerifier).verify(OAuthProvider.GOOGLE, IDENTITY_TOKEN, RAW_NONCE, List.of("google-client"));
    }

    @Test
    void googleVerifier_mapsStringVerifiedEmailClaimCaseInsensitively() {
        var claims = claims("google-subject", "google@example.com", "TRUE");
        when(tokenVerifier.verify(OAuthProvider.GOOGLE, IDENTITY_TOKEN, RAW_NONCE, List.of("google-client")))
                .thenReturn(claims);

        var identity = new GoogleOAuthProviderVerifier(tokenVerifier, properties)
                .verify(new OAuthTokenCredential(OAuthProvider.GOOGLE, IDENTITY_TOKEN, RAW_NONCE, null));

        assertThat(identity.emailVerified()).isTrue();
    }

    @Test
    void googleVerifier_verifiesExchangedTokenWithoutRequestNonce() {
        var claims = claims("google-subject", "google@example.com", true);
        when(tokenVerifier.verifyExchangedToken(OAuthProvider.GOOGLE, IDENTITY_TOKEN, List.of("google-client")))
                .thenReturn(claims);

        var identity = new GoogleOAuthProviderVerifier(tokenVerifier, properties)
                .verifyExchangedToken(new OAuthTokenCredential(OAuthProvider.GOOGLE, IDENTITY_TOKEN, RAW_NONCE, null));

        assertThat(identity.subject()).isEqualTo("google-subject");
        verify(tokenVerifier).verifyExchangedToken(OAuthProvider.GOOGLE, IDENTITY_TOKEN, List.of("google-client"));
    }

    @Test
    void appleVerifier_mapsStringAndMissingEmailClaims() {
        var claims = claims("apple-subject", null, "false");
        when(tokenVerifier.verify(OAuthProvider.APPLE, IDENTITY_TOKEN, RAW_NONCE, List.of("apple-client")))
                .thenReturn(claims);

        var identity = new AppleOAuthProviderVerifier(tokenVerifier, properties)
                .verify(new OAuthTokenCredential(OAuthProvider.APPLE, IDENTITY_TOKEN, RAW_NONCE, null));

        assertThat(identity.provider()).isEqualTo(OAuthProvider.APPLE);
        assertThat(identity.subject()).isEqualTo("apple-subject");
        assertThat(identity.email()).isNull();
        assertThat(identity.emailVerified()).isFalse();
        verify(tokenVerifier).verify(OAuthProvider.APPLE, IDENTITY_TOKEN, RAW_NONCE, List.of("apple-client"));
    }

    @Test
    void appleVerifier_mapsBooleanEmailClaim() {
        var claims = claims("apple-subject", "apple@example.com", true);
        when(tokenVerifier.verify(OAuthProvider.APPLE, IDENTITY_TOKEN, RAW_NONCE, List.of("apple-client")))
                .thenReturn(claims);

        var identity = new AppleOAuthProviderVerifier(tokenVerifier, properties)
                .verify(new OAuthTokenCredential(OAuthProvider.APPLE, IDENTITY_TOKEN, RAW_NONCE, null));

        assertThat(identity.email()).isEqualTo("apple@example.com");
        assertThat(identity.emailVerified()).isTrue();
    }

    private Claims claims(String subject, String email, Object emailVerified) {
        var claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn(subject);
        when(claims.get("email", String.class)).thenReturn(email);
        when(claims.get("email_verified")).thenReturn(emailVerified);
        return claims;
    }
}
