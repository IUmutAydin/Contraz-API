package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.oauth.JwksKeyProvider;
import com.founder.userservice.service.oauth.JwksTokenVerifier;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import javax.crypto.spec.SecretKeySpec;
import java.security.KeyPair;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.eq;

@ExtendWith(MockitoExtension.class)
class JwksTokenVerifierTest {

    private static final String KEY_ID = "test-key";
    private static final String RAW_NONCE = "nonce-value-long-enough";
    private static final List<String> AUDIENCES = List.of("mobile-client-id");

    @Mock
    private JwksKeyProvider jwksKeyProvider;

    private KeyPair keyPair;
    private JwksTokenVerifier verifier;

    @BeforeEach
    void setUp() {
        keyPair = OAuthTestKeys.generateRsaKeyPair();
        verifier = new JwksTokenVerifier(jwksKeyProvider);
        Mockito.lenient().when(jwksKeyProvider.getSigningKey(OAuthProvider.GOOGLE, KEY_ID))
                .thenReturn(keyPair.getPublic());
    }

    @Test
    void verify_validIdentityTokenWithRawNonce_returnsClaims() {
        var token = token(List.of("mobile-client-id"), "provider-subject", Instant.now().plusSeconds(300), RAW_NONCE);

        var claims = verifier.verify(OAuthProvider.GOOGLE, token, RAW_NONCE, AUDIENCES);

        assertThat(claims.getSubject()).isEqualTo("provider-subject");
        verify(jwksKeyProvider).getSigningKey(OAuthProvider.GOOGLE, KEY_ID);
    }

    @Test
    void verify_validIdentityTokenWithHashedNonce_returnsClaims() throws Exception {
        var digest = MessageDigest.getInstance("SHA-256").digest(RAW_NONCE.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var hashedNonce = HexFormat.of().formatHex(digest);
        var token = token(List.of("mobile-client-id"), "provider-subject", Instant.now().plusSeconds(300), hashedNonce);

        var claims = verifier.verify(OAuthProvider.GOOGLE, token, RAW_NONCE, AUDIENCES);

        assertThat(claims.getSubject()).isEqualTo("provider-subject");
    }

    @Test
    void verifyExchangedToken_withDifferentNonceStillValidatesIdentityClaims() {
        var token = token(List.of("mobile-client-id"), "provider-subject",
                Instant.now().plusSeconds(300), "different-auth-request-nonce");

        var claims = verifier.verifyExchangedToken(OAuthProvider.GOOGLE, token, AUDIENCES);

        assertThat(claims.getSubject()).isEqualTo("provider-subject");
    }

    @Test
    void verifyExchangedToken_withoutNonceStillValidatesIdentityClaims() {
        var token = token(List.of("mobile-client-id"), "provider-subject", Instant.now().plusSeconds(300), null);

        var claims = verifier.verifyExchangedToken(OAuthProvider.GOOGLE, token, AUDIENCES);

        assertThat(claims.getSubject()).isEqualTo("provider-subject");
    }

    @Test
    void verifyExchangedToken_wrongAudience_failsAsInvalidProviderToken() {
        var token = token(List.of("other-client-id"), "provider-subject",
                Instant.now().plusSeconds(300), "different-auth-request-nonce");

        assertThatThrownBy(() -> verifier.verifyExchangedToken(OAuthProvider.GOOGLE, token, AUDIENCES))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.PROVIDER_TOKEN_INVALID);
    }

    @Test
    void verify_blankConfiguredAudiences_failsAsConfigurationError() {
        var token = token(List.of("mobile-client-id"), "provider-subject", Instant.now().plusSeconds(300), RAW_NONCE);

        assertThatThrownBy(() -> verifier.verify(OAuthProvider.GOOGLE, token, RAW_NONCE, List.of(" ")))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
    }

    @Test
    void verify_missingConfiguredAudiences_failsAsConfigurationError() {
        assertThatThrownBy(() -> verifier.verify(OAuthProvider.GOOGLE, "token", RAW_NONCE, List.of()))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
    }

    @Test
    void verify_invalidSignature_failsAsInvalidProviderToken() {
        var anotherKeyPair = OAuthTestKeys.generateRsaKeyPair();
        var token = OAuthTestKeys.signedIdentityToken(anotherKeyPair, KEY_ID, OAuthProvider.GOOGLE,
                AUDIENCES, "provider-subject", Instant.now().plusSeconds(300), RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_unsupportedSignatureAlgorithm_failsAsInvalidProviderToken() {
        var token = Jwts.builder()
                .issuer("https://accounts.google.com")
                .subject("provider-subject")
                .audience().add("mobile-client-id").and()
                .expiration(java.util.Date.from(Instant.now().plusSeconds(300)))
                .claim("nonce", RAW_NONCE)
                .signWith(new SecretKeySpec(new byte[32], "HmacSHA256"), Jwts.SIG.HS256)
                .header().keyId(KEY_ID).and()
                .compact();

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_wrongIssuer_failsAsInvalidProviderToken() {
        var token = Jwts.builder()
                .issuer("https://attacker.example")
                .subject("provider-subject")
                .audience().add("mobile-client-id").and()
                .expiration(java.util.Date.from(Instant.now().plusSeconds(300)))
                .claim("nonce", RAW_NONCE)
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .header().keyId(KEY_ID).and()
                .compact();

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_wrongAudience_failsAsInvalidProviderToken() {
        var token = token(List.of("other-client-id"), "provider-subject", Instant.now().plusSeconds(300), RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_multipleAudiences_failsAsInvalidProviderToken() {
        var token = token(List.of("mobile-client-id", "other-client-id"), "provider-subject",
                Instant.now().plusSeconds(300), RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_expiredToken_failsAsInvalidProviderToken() {
        var token = token(AUDIENCES, "provider-subject", Instant.now().minusSeconds(60), RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_missingExpiration_failsAsInvalidProviderToken() {
        var token = token(AUDIENCES, "provider-subject", null, RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_missingSubject_failsAsInvalidProviderToken() {
        var token = token(AUDIENCES, null, Instant.now().plusSeconds(300), RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_subjectLongerThanColumnLimit_failsAsInvalidProviderToken() {
        var token = token(AUDIENCES, "s".repeat(256), Instant.now().plusSeconds(300), RAW_NONCE);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_missingNonce_failsAsInvalidProviderToken() {
        var token = token(AUDIENCES, "provider-subject", Instant.now().plusSeconds(300), null);

        assertInvalidToken(token, RAW_NONCE, AUDIENCES);
    }

    @Test
    void verify_mismatchedOrBlankRawNonce_failsAsInvalidProviderToken() {
        var token = token(AUDIENCES, "provider-subject", Instant.now().plusSeconds(300), RAW_NONCE);

        assertInvalidToken(token, "another-nonce-value", AUDIENCES);
        assertInvalidToken(token, " ", AUDIENCES);
        assertInvalidToken(token, null, AUDIENCES);
    }

    @Test
    void verify_malformedToken_failsAsInvalidProviderToken() {
        assertInvalidToken("not-a-jwt", RAW_NONCE, AUDIENCES);
    }

    private String token(List<String> audiences, String subject, Instant expiration, String nonce) {
        return OAuthTestKeys.signedIdentityToken(keyPair, KEY_ID, OAuthProvider.GOOGLE,
                audiences, subject, expiration, nonce);
    }

    private void assertInvalidToken(String token, String nonce, List<String> audiences) {
        assertThatThrownBy(() -> verifier.verify(OAuthProvider.GOOGLE, token, nonce, audiences))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.PROVIDER_TOKEN_INVALID);
    }
}
