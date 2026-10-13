package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.config.OAuthProviderProperties;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.oauth.AppleOAuthProviderTokenClient;
import com.founder.userservice.service.oauth.GoogleOAuthProviderTokenClient;
import com.founder.userservice.exception.error.oauth.OAuthProviderUnavailableException;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class OAuthProviderTokenClientTest {

    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private MockRestServiceServer server;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        requestBody.set(null);
        var builder = RestClient.builder()
                .requestInterceptor((request, body, execution) -> {
                    requestBody.set(new String(body, StandardCharsets.UTF_8));
                    return execution.execute(request, body);
                });
        server = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.build();
    }

    @Test
    void googleExchangeAuthorizationCode_sendsConfiguredClientAndMapsTokens() {
        var properties = googleProperties();
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("code=authorization-code"),
                        org.hamcrest.Matchers.containsString("client_id=google-client"),
                        org.hamcrest.Matchers.containsString("client_secret=google-secret"),
                        org.hamcrest.Matchers.containsString("grant_type=authorization_code"))))
                .andRespond(withSuccess("""
                        {"id_token":"identity-token","refresh_token":"refresh-token","access_token":"access-token"}
                        """, MediaType.APPLICATION_JSON));
        var client = new GoogleOAuthProviderTokenClient(restClient, properties);

        var result = client.exchangeAuthorizationCode("authorization-code");

        assertThat(result.provider()).isEqualTo(OAuthProvider.GOOGLE);
        assertThat(result.identityToken()).isEqualTo("identity-token");
        assertThat(result.refreshToken()).isEqualTo("refresh-token");
        assertThat(result.accessToken()).isEqualTo("access-token");
        server.verify();
    }

    @Test
    void googleExchangeAuthorizationCode_transientHttpErrorMapsToProviderUnavailable() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        var client = new GoogleOAuthProviderTokenClient(restClient, googleProperties());

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("authorization-code"))
                .isInstanceOf(OAuthProviderUnavailableException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_UNAVAILABLE);
        server.verify();
    }

    @Test
    void googleExchangeAuthorizationCode_permanentHttpErrorMapsToInvalidToken() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));
        var client = new GoogleOAuthProviderTokenClient(restClient, googleProperties());

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("authorization-code"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.PROVIDER_TOKEN_INVALID);
        server.verify();
    }

    @Test
    void googleExchangeAuthorizationCode_missingIdentityTokenIsRejected() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess("{\"access_token\":\"access-token\"}", MediaType.APPLICATION_JSON));
        var client = new GoogleOAuthProviderTokenClient(restClient, googleProperties());

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("authorization-code"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.PROVIDER_TOKEN_INVALID);
        server.verify();
    }

    @Test
    void googleExchangeAuthorizationCode_missingClientConfigurationFailsBeforeHttpRequest() {
        var client = new GoogleOAuthProviderTokenClient(restClient, new OAuthProviderProperties());

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("authorization-code"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
        server.verify();
    }

    @Test
    void googleRevoke_sendsProviderToken() {
        server.expect(requestTo("https://oauth2.googleapis.com/revoke"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("token=google-refresh-token")))
                .andRespond(withSuccess());
        var client = new GoogleOAuthProviderTokenClient(restClient, googleProperties());

        client.revoke("google-refresh-token", "refresh_token");

        server.verify();
    }

    @Test
    void appleExchangeAuthorizationCode_signsClientSecretAndMapsTokenResponse() throws Exception {
        var keyPair = generateEcKeyPair();
        var properties = appleProperties(keyPair);
        server.expect(requestTo("https://appleid.apple.com/auth/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("code=apple-code"),
                        org.hamcrest.Matchers.containsString("client_id=apple-client"),
                        org.hamcrest.Matchers.containsString("client_secret="),
                        org.hamcrest.Matchers.containsString("grant_type=authorization_code"))))
                .andRespond(withSuccess("""
                        {"id_token":"apple-identity-token","refresh_token":"apple-refresh-token","access_token":"apple-access-token"}
                        """, MediaType.APPLICATION_JSON));
        var client = new AppleOAuthProviderTokenClient(restClient, properties);

        var result = client.exchangeAuthorizationCode("apple-code");

        assertThat(result.provider()).isEqualTo(OAuthProvider.APPLE);
        assertThat(result.identityToken()).isEqualTo("apple-identity-token");
        assertThat(result.refreshToken()).isEqualTo("apple-refresh-token");
        assertThat(result.accessToken()).isEqualTo("apple-access-token");
        var secret = formValue(requestBody.get(), "client_secret");
        var signedClientSecret = Jwts.parser()
                .verifyWith((ECPublicKey) keyPair.getPublic())
                .build()
                .parseSignedClaims(secret);
        assertThat(signedClientSecret.getHeader().getKeyId()).isEqualTo("apple-key-id");
        assertThat(signedClientSecret.getPayload().getIssuer()).isEqualTo("apple-team-id");
        assertThat(signedClientSecret.getPayload().getSubject()).isEqualTo("apple-client");
        assertThat(signedClientSecret.getPayload().getAudience()).containsExactly("https://appleid.apple.com");
        assertThat(signedClientSecret.getPayload().getExpiration().toInstant())
                .isAfter(java.time.Instant.now())
                .isBeforeOrEqualTo(java.time.Instant.now().plusSeconds(300));
        server.verify();
    }

    @Test
    void appleExchangeAuthorizationCode_transientHttpErrorMapsToProviderUnavailable() throws Exception {
        var properties = appleProperties(generateEcKeyPair());
        server.expect(requestTo("https://appleid.apple.com/auth/token"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
        var client = new AppleOAuthProviderTokenClient(restClient, properties);

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("apple-code"))
                .isInstanceOf(OAuthProviderUnavailableException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_UNAVAILABLE);
        server.verify();
    }

    @Test
    void appleExchangeAuthorizationCode_missingClientSecretConfigurationFailsBeforeHttpRequest() {
        var client = new AppleOAuthProviderTokenClient(restClient, new OAuthProviderProperties());

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("apple-code"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
        server.verify();
    }

    @Test
    void appleRevoke_sendsTokenTypeHintAndSignedClientAuthentication() throws Exception {
        var keyPair = generateEcKeyPair();
        server.expect(requestTo("https://appleid.apple.com/auth/revoke"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("token=apple-refresh-token"),
                        org.hamcrest.Matchers.containsString("token_type_hint=refresh_token"),
                        org.hamcrest.Matchers.containsString("client_secret="))))
                .andRespond(withSuccess());
        var client = new AppleOAuthProviderTokenClient(restClient, appleProperties(keyPair));

        client.revoke("apple-refresh-token", "refresh_token");

        assertThat(formValue(requestBody.get(), "client_id")).isEqualTo("apple-client");
        var signedClientSecret = Jwts.parser()
                .verifyWith((ECPublicKey) keyPair.getPublic())
                .build()
                .parseSignedClaims(formValue(requestBody.get(), "client_secret"));
        assertThat(signedClientSecret.getPayload().getIssuer()).isEqualTo("apple-team-id");
        server.verify();
    }

    @Test
    void appleExchangeAuthorizationCode_invalidPrivateKeyMapsToConfigurationError() {
        var properties = new OAuthProviderProperties();
        properties.getApple().setClientId("apple-client");
        properties.getApple().setTeamId("apple-team-id");
        properties.getApple().setKeyId("apple-key-id");
        properties.getApple().setPrivateKey("malformed-private-key");
        var client = new AppleOAuthProviderTokenClient(restClient, properties);

        assertThatThrownBy(() -> client.exchangeAuthorizationCode("apple-code"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
        server.verify();
    }

    private OAuthProviderProperties googleProperties() {
        var properties = new OAuthProviderProperties();
        properties.getGoogle().setClientId("google-client");
        properties.getGoogle().setClientSecret("google-secret");
        return properties;
    }

    private OAuthProviderProperties appleProperties(KeyPair keyPair) {
        var properties = new OAuthProviderProperties();
        properties.getApple().setClientId("apple-client");
        properties.getApple().setTeamId("apple-team-id");
        properties.getApple().setKeyId("apple-key-id");
        properties.getApple().setPrivateKey("-----BEGIN PRIVATE KEY-----\n"
                + Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----");
        return properties;
    }

    private KeyPair generateEcKeyPair() throws Exception {
        var generator = KeyPairGenerator.getInstance("EC");
        generator.initialize(new ECGenParameterSpec("secp256r1"));
        return generator.generateKeyPair();
    }

    private String formValue(String body, String name) {
        var decoded = URLDecoder.decode(body, StandardCharsets.UTF_8);
        return Arrays.stream(decoded.split("&"))
                .filter(value -> value.startsWith(name + "="))
                .map(value -> value.substring(name.length() + 1))
                .findFirst()
                .orElseThrow();
    }
}
