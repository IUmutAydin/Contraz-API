package com.founder.userservice.service.oauth;

import com.founder.userservice.config.OAuthProviderProperties;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.PROVIDER_TOKEN_INVALID;

@Component
@Slf4j
public class AppleOAuthProviderTokenClient implements OAuthProviderTokenClient {

    private static final String APPLE_BASE_URI = "https://appleid.apple.com";

    private final RestClient restClient;
    private final OAuthProviderProperties properties;

    public AppleOAuthProviderTokenClient(
            @Qualifier("oauthProviderRestClient") RestClient restClient,
            OAuthProviderProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Override
    public OAuthProvider provider() {
        return OAuthProvider.APPLE;
    }

    @Override
    public OAuthTokenExchangeResult exchangeAuthorizationCode(String authorizationCode) {
        var form = clientForm();
        form.add("code", authorizationCode);
        form.add("grant_type", "authorization_code");
        try {
            var response = restClient.post()
                    .uri(APPLE_BASE_URI + "/auth/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TokenResponse.class);
            if (response == null || isBlank(response.idToken())) {
                log.warn("OAuth authorization code exchange returned no identity token for provider={}", provider());
                throw new AuthenticationException(PROVIDER_TOKEN_INVALID);
            }
            return new OAuthTokenExchangeResult(provider(), response.idToken(), response.refreshToken(), response.accessToken());
        } catch (RestClientResponseException exception) {
            var status = exception.getStatusCode();
            if (status.value() == 408 || status.value() == 429 || status.is5xxServerError()) {
                throw new OAuthProviderUnavailableException(exception);
            }
            log.warn("OAuth authorization code exchange was rejected for provider={} status={} providerError={}",
                    provider(), status.value(), OAuthProviderErrorCode.parse(exception.getResponseBodyAsString()));
            throw new AuthenticationException(PROVIDER_TOKEN_INVALID);
        } catch (RestClientException exception) {
            throw new OAuthProviderUnavailableException(exception);
        }
    }

    @Override
    public void revoke(String token, String tokenTypeHint) {
        var form = clientForm();
        form.add("token", token);
        form.add("token_type_hint", tokenTypeHint);
        restClient.post()
                .uri(APPLE_BASE_URI + "/auth/revoke")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }

    private LinkedMultiValueMap<String, String> clientForm() {
        var provider = properties.getApple();
        if (isBlank(provider.getClientId()) || isBlank(provider.getTeamId())
                || isBlank(provider.getKeyId()) || isBlank(provider.getPrivateKey())) {
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID);
        }
        var form = new LinkedMultiValueMap<String, String>();
        form.add("client_id", provider.getClientId());
        form.add("client_secret", createClientSecret(provider));
        return form;
    }

    private String createClientSecret(OAuthProviderProperties.Provider provider) {
        try {
            var privateKey = parsePrivateKey(provider.getPrivateKey());
            var now = Instant.now();
            return Jwts.builder()
                    .issuer(provider.getTeamId())
                    .subject(provider.getClientId())
                    .audience().add(APPLE_BASE_URI).and()
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plusSeconds(300)))
                    .header().keyId(provider.getKeyId()).and()
                    .signWith(privateKey, Jwts.SIG.ES256)
                    .compact();
        } catch (Exception exception) {
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID, exception);
        }
    }

    private PrivateKey parsePrivateKey(String value) throws Exception {
        var normalized = value.replace("\\n", "\n")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        var keySpec = new PKCS8EncodedKeySpec(Base64.getDecoder().decode(normalized));
        return KeyFactory.getInstance("EC").generatePrivate(keySpec);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record TokenResponse(String access_token, String refresh_token, String id_token) {
        @Override
        public String toString() {
            return "TokenResponse[redacted=true]";
        }

        private String accessToken() {
            return access_token;
        }

        private String refreshToken() {
            return refresh_token;
        }

        private String idToken() {
            return id_token;
        }
    }
}
