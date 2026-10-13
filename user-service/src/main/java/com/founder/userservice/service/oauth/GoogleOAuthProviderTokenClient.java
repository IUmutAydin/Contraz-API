package com.founder.userservice.service.oauth;

import com.founder.userservice.config.OAuthProviderProperties;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;
import static com.founder.userservice.exception.handler.BusinessErrorCodes.PROVIDER_TOKEN_INVALID;

@Component
@Slf4j
public class GoogleOAuthProviderTokenClient implements OAuthProviderTokenClient {

    private static final String TOKEN_URI = "https://oauth2.googleapis.com/token";
    private static final String REVOKE_URI = "https://oauth2.googleapis.com/revoke";

    private final RestClient restClient;
    private final OAuthProviderProperties properties;

    public GoogleOAuthProviderTokenClient(
            @Qualifier("oauthProviderRestClient") RestClient restClient,
            OAuthProviderProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Override
    public OAuthProvider provider() {
        return OAuthProvider.GOOGLE;
    }

    @Override
    public OAuthTokenExchangeResult exchangeAuthorizationCode(String authorizationCode) {
        var provider = properties.getGoogle();
        if (isBlank(provider.getClientId()) || isBlank(provider.getClientSecret())) {
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID);
        }

        var form = new LinkedMultiValueMap<String, String>();
        form.add("code", authorizationCode);
        form.add("client_id", provider.getClientId());
        form.add("client_secret", provider.getClientSecret());
        form.add("grant_type", "authorization_code");
        form.add("redirect_uri", "");
        try {
            var response = restClient.post()
                    .uri(TOKEN_URI)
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
        var form = new LinkedMultiValueMap<String, String>();
        form.add("token", token);
        restClient.post()
                .uri(REVOKE_URI)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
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
