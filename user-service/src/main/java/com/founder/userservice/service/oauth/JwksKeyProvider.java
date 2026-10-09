package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_KEYS_UNAVAILABLE;

@Component
@Slf4j
public class JwksKeyProvider {

    private static final Pattern MAX_AGE_PATTERN = Pattern.compile("(?:^|,)\\s*max-age=(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Duration DEFAULT_MAX_AGE = Duration.ofMinutes(5);
    private static final Duration MAX_CACHE_AGE = Duration.ofHours(24);

    private final RestClient oauthJwksRestClient;
    private final Map<OAuthProvider, CachedKeySet> cache = new ConcurrentHashMap<>();

    public JwksKeyProvider(@Qualifier("oauthJwksRestClient") RestClient oauthJwksRestClient) {
        this.oauthJwksRestClient = oauthJwksRestClient;
    }

    public PublicKey getSigningKey(OAuthProvider provider, String keyId) {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("Provider token key identifier is missing");
        }

        var current = cache.get(provider);
        if (current == null || current.expiresAt().isBefore(Instant.now()) || !current.keys().containsKey(keyId)) {
            current = fetch(provider);
            cache.put(provider, current);
        }

        PublicKey publicKey = current.keys().get(keyId);
        if (publicKey == null) {
            throw new IllegalArgumentException("Provider token signing key is not recognized");
        }
        return publicKey;
    }

    private CachedKeySet fetch(OAuthProvider provider) {
        ResponseEntity<Map> response;
        try {
            response = oauthJwksRestClient.get()
                    .uri(provider.getJwksUri())
                    .retrieve()
                    .toEntity(Map.class);
        } catch (RestClientException exception) {
            log.error("Failed to retrieve OAuth signing keys for provider={}", provider, exception);
            throw new AuthenticationException(OAUTH_PROVIDER_KEYS_UNAVAILABLE, exception);
        }
        Map<?, ?> body = response.getBody();
        if (body == null || !(body.get("keys") instanceof List<?> jwks)) {
            log.error("OAuth signing key set has an invalid format for provider={}", provider);
            throw new AuthenticationException(OAUTH_PROVIDER_KEYS_UNAVAILABLE);
        }

        var keys = new HashMap<String, PublicKey>();
        for (Object item : jwks) {
            if (item instanceof Map<?, ?> jwk) {
                var publicKey = toRsaPublicKey(jwk);
                var kid = stringValue(jwk.get("kid"));
                if (publicKey != null && kid != null && !kid.isBlank()) {
                    keys.put(kid, publicKey);
                }
            }
        }
        if (keys.isEmpty()) {
            log.error("OAuth signing key set has no supported keys for provider={}", provider);
            throw new AuthenticationException(OAUTH_PROVIDER_KEYS_UNAVAILABLE);
        }

        return new CachedKeySet(Map.copyOf(keys), Instant.now().plus(maxAge(response.getHeaders())));
    }

    private PublicKey toRsaPublicKey(Map<?, ?> jwk) {
        if (!"RSA".equals(stringValue(jwk.get("kty")))) {
            return null;
        }
        String algorithm = stringValue(jwk.get("alg"));
        if (algorithm != null && !"RS256".equals(algorithm)) {
            return null;
        }
        String use = stringValue(jwk.get("use"));
        if (use != null && !"sig".equals(use)) {
            return null;
        }

        String modulus = stringValue(jwk.get("n"));
        String exponent = stringValue(jwk.get("e"));
        if (modulus == null || exponent == null) {
            return null;
        }

        try {
            var decoder = Base64.getUrlDecoder();
            var modulusValue = new BigInteger(1, decoder.decode(modulus));
            var exponentValue = new BigInteger(1, decoder.decode(exponent));
            var keySpec = new RSAPublicKeySpec(modulusValue, exponentValue);
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(keySpec);
        } catch (Exception exception) {
            return null;
        }
    }

    private Duration maxAge(HttpHeaders headers) {
        String cacheControl = headers.getFirst(HttpHeaders.CACHE_CONTROL);
        if (cacheControl == null) {
            return DEFAULT_MAX_AGE;
        }
        Matcher matcher = MAX_AGE_PATTERN.matcher(cacheControl);
        if (!matcher.find()) {
            return DEFAULT_MAX_AGE;
        }
        try {
            long seconds = Long.parseLong(matcher.group(1));
            return Duration.ofSeconds(Math.min(seconds, MAX_CACHE_AGE.toSeconds()));
        } catch (NumberFormatException exception) {
            return DEFAULT_MAX_AGE;
        }
    }

    private String stringValue(Object value) {
        return value instanceof String string ? string : null;
    }

    private record CachedKeySet(Map<String, PublicKey> keys, Instant expiresAt) {
    }
}
