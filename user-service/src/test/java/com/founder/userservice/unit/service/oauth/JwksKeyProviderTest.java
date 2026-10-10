package com.founder.userservice.unit.service.oauth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.oauth.JwksKeyProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.security.interfaces.RSAPublicKey;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class JwksKeyProviderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockRestServiceServer server;
    private JwksKeyProvider keyProvider;

    @BeforeEach
    void setUp() {
        var builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        keyProvider = new JwksKeyProvider(builder.build());
    }

    @Test
    void getSigningKey_fetchesRsaKeyAndCachesIt() throws Exception {
        var keyPair = OAuthTestKeys.generateRsaKeyPair();
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(jwksJson(List.of(OAuthTestKeys.rsaJwk((RSAPublicKey) keyPair.getPublic(), "key-1"))),
                        MediaType.APPLICATION_JSON));

        var first = keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1");
        var second = keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1");

        assertThat(first).isEqualTo(keyPair.getPublic());
        assertThat(second).isSameAs(first);
        server.verify();
    }

    @Test
    void getSigningKey_zeroMaxAgeForcesJwksRefresh() throws Exception {
        var keyPair = OAuthTestKeys.generateRsaKeyPair();
        var body = jwksJson(List.of(OAuthTestKeys.rsaJwk((RSAPublicKey) keyPair.getPublic(), "key-1")));
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(request -> cacheableResponse(body));
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(request -> cacheableResponse(body));

        assertThat(keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1")).isEqualTo(keyPair.getPublic());
        Thread.sleep(10);
        assertThat(keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1")).isEqualTo(keyPair.getPublic());
        server.verify();
    }

    @Test
    void getSigningKey_unknownKeyRefreshesJwksThenRejectsIt() throws Exception {
        var keyPair = OAuthTestKeys.generateRsaKeyPair();
        var body = jwksJson(List.of(OAuthTestKeys.rsaJwk((RSAPublicKey) keyPair.getPublic(), "key-1")));
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        assertThat(keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1")).isEqualTo(keyPair.getPublic());
        assertThatThrownBy(() -> keyProvider.getSigningKey(OAuthProvider.GOOGLE, "rotated-key"))
                .isInstanceOf(IllegalArgumentException.class);

        server.verify();
    }

    @Test
    void getSigningKey_ignoresUnsupportedJwkEntries() throws Exception {
        var keyPair = OAuthTestKeys.generateRsaKeyPair();
        var supportedKey = OAuthTestKeys.rsaJwk((RSAPublicKey) keyPair.getPublic(), "key-1");
        var wrongAlgorithm = Map.of("kty", "RSA", "kid", "wrong-alg", "alg", "RS512", "use", "sig",
                "n", supportedKey.get("n"), "e", supportedKey.get("e"));
        var encryptionKey = Map.of("kty", "RSA", "kid", "encryption", "alg", "RS256", "use", "enc",
                "n", supportedKey.get("n"), "e", supportedKey.get("e"));
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(withSuccess(jwksJson(List.of(wrongAlgorithm, encryptionKey, supportedKey)),
                        MediaType.APPLICATION_JSON));
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(withSuccess(jwksJson(List.of(wrongAlgorithm, encryptionKey, supportedKey)),
                        MediaType.APPLICATION_JSON));

        assertThat(keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1")).isEqualTo(keyPair.getPublic());
        assertThatThrownBy(() -> keyProvider.getSigningKey(OAuthProvider.GOOGLE, "wrong-alg"))
                .isInstanceOf(IllegalArgumentException.class);
        server.verify();
    }

    @Test
    void getSigningKey_emptyOrMalformedKeySet_failsAsUnavailable() throws Exception {
        server.expect(requestTo(OAuthProvider.GOOGLE.getJwksUri()))
                .andRespond(withSuccess("{\"keys\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> keyProvider.getSigningKey(OAuthProvider.GOOGLE, "key-1"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_KEYS_UNAVAILABLE);
        server.verify();
    }

    @Test
    void getSigningKey_providerHttpFailure_failsAsUnavailable() {
        server.expect(requestTo(OAuthProvider.APPLE.getJwksUri()))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());

        assertThatThrownBy(() -> keyProvider.getSigningKey(OAuthProvider.APPLE, "key-1"))
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_KEYS_UNAVAILABLE);
        server.verify();
    }

    @Test
    void getSigningKey_missingKeyId_rejectsWithoutHttpRequest() {
        assertThatThrownBy(() -> keyProvider.getSigningKey(OAuthProvider.GOOGLE, " "))
                .isInstanceOf(IllegalArgumentException.class);
        server.verify();
    }

    private String jwksJson(List<Map<String, Object>> keys) throws Exception {
        return objectMapper.writeValueAsString(Map.of("keys", keys));
    }

    private MockClientHttpResponse cacheableResponse(String body) {
        var response = new MockClientHttpResponse(body.getBytes(java.nio.charset.StandardCharsets.UTF_8), HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().setCacheControl("max-age=0");
        return response;
    }
}
