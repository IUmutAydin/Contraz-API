package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.ProtectedHeader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.PROVIDER_TOKEN_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.SERVER_ERROR;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwksTokenVerifier {

    private static final String SIGNATURE_ALGORITHM = "RS256";

    private final JwksKeyProvider jwksKeyProvider;

    public Claims verify(OAuthProvider provider,
                         String identityToken,
                         String rawNonce,
                         List<String> configuredAudiences) {
        return verify(provider, identityToken, rawNonce, configuredAudiences, true);
    }

    public Claims verifyExchangedToken(OAuthProvider provider,
                                       String identityToken,
                                       List<String> configuredAudiences) {
        return verify(provider, identityToken, null, configuredAudiences, false);
    }

    private Claims verify(OAuthProvider provider,
                          String identityToken,
                          String rawNonce,
                          List<String> configuredAudiences,
                          boolean nonceRequired) {
        var audiences = configuredAudiences.stream()
                .filter(audience -> audience != null && !audience.isBlank())
                .collect(Collectors.toUnmodifiableSet());
        if (audiences.isEmpty()) {
            log.error("OAuth provider audience is not configured for provider={}", provider);
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID);
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .keyLocator(new LocatorAdapter<Key>() {
                        @Override
                        protected Key locate(ProtectedHeader header) {
                            if (!SIGNATURE_ALGORITHM.equals(header.getAlgorithm())) {
                                throw new IllegalArgumentException("Provider token algorithm is not allowed");
                            }
                            return jwksKeyProvider.getSigningKey(provider, header.getKeyId());
                        }
                    })
                    .build()
                    .parseSignedClaims(identityToken)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException exception) {
            log.warn("OAuth identity token parsing or signature validation failed for provider={}", provider);
            throw new AuthenticationException(PROVIDER_TOKEN_INVALID);
        }

        try {
            validateClaims(provider, claims, rawNonce, audiences, nonceRequired);
            return claims;
        } catch (InvalidIdentityClaimException exception) {
            log.warn("OAuth identity token claim rejected for provider={} claim={}", provider, exception.claim());
            throw new AuthenticationException(PROVIDER_TOKEN_INVALID);
        } catch (IllegalArgumentException exception) {
            log.warn("OAuth identity token claim validation failed for provider={}", provider);
            throw new AuthenticationException(PROVIDER_TOKEN_INVALID);
        }
    }

    private void validateClaims(OAuthProvider provider,
                                Claims claims,
                                String rawNonce,
                                Set<String> configuredAudiences,
                                boolean nonceRequired) {
        if (!provider.getAcceptedIssuers().contains(claims.getIssuer())) {
            throw new InvalidIdentityClaimException("issuer");
        }

        var tokenAudiences = claims.getAudience();
        if (tokenAudiences == null || tokenAudiences.size() != 1
                || !configuredAudiences.contains(tokenAudiences.iterator().next())) {
            throw new InvalidIdentityClaimException("audience");
        }

        var expiration = claims.getExpiration();
        if (expiration == null || !expiration.toInstant().isAfter(Instant.now())) {
            throw new InvalidIdentityClaimException("expiration");
        }

        String subject = claims.getSubject();
        if (subject == null || subject.isBlank() || subject.length() > 255) {
            throw new InvalidIdentityClaimException("subject");
        }

        if (nonceRequired) {
            Object nonceValue = claims.get("nonce");
            if (!(nonceValue instanceof String tokenNonce) || rawNonce == null || rawNonce.isBlank()
                    || !nonceMatches(tokenNonce, rawNonce)) {
                throw new InvalidIdentityClaimException("nonce");
            }
        }
    }

    private boolean nonceMatches(String tokenNonce, String rawNonce) {
        return constantTimeEquals(tokenNonce, rawNonce)
                || constantTimeEquals(tokenNonce, sha256Hex(rawNonce));
    }

    private boolean constantTimeEquals(String first, String second) {
        return MessageDigest.isEqual(
                first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8));
    }

    private String sha256Hex(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            log.error("SHA-256 is unavailable for OAuth nonce verification", exception);
            throw new AuthenticationException(SERVER_ERROR, exception);
        }
    }

    private static final class InvalidIdentityClaimException extends IllegalArgumentException {

        private final String claim;

        private InvalidIdentityClaimException(String claim) {
            this.claim = claim;
        }

        private String claim() {
            return claim;
        }
    }
}
