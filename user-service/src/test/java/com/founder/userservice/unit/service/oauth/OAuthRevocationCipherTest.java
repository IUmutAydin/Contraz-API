package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;
import com.founder.userservice.service.oauth.OAuthRevocationCipher;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuthRevocationCipherTest {

    private static final String ENCRYPTION_KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptAndDecrypt_roundTripsProviderToken() {
        var cipher = new OAuthRevocationCipher(ENCRYPTION_KEY);

        var ciphertext = cipher.encrypt("provider-refresh-token");

        assertThat(cipher.decrypt(ciphertext)).isEqualTo("provider-refresh-token");
        assertThat(ciphertext).isNotEqualTo("provider-refresh-token");
    }

    @Test
    void encrypt_usesFreshInitializationVectorForEachCall() {
        var cipher = new OAuthRevocationCipher(ENCRYPTION_KEY);

        var first = cipher.encrypt("same-token");
        var second = cipher.encrypt("same-token");

        assertThat(first).isNotEqualTo(second);
        assertThat(cipher.decrypt(first)).isEqualTo("same-token");
        assertThat(cipher.decrypt(second)).isEqualTo("same-token");
    }

    @Test
    void decrypt_tamperedCiphertext_failsAsConfigurationError() {
        var cipher = new OAuthRevocationCipher(ENCRYPTION_KEY);
        var encryptedBytes = Base64.getDecoder().decode(cipher.encrypt("provider-token"));
        encryptedBytes[encryptedBytes.length - 1] ^= 1;

        assertConfigurationFailure(() -> cipher.decrypt(Base64.getEncoder().encodeToString(encryptedBytes)));
    }

    @Test
    void decrypt_malformedCiphertext_failsAsConfigurationError() {
        assertConfigurationFailure(() -> new OAuthRevocationCipher(ENCRYPTION_KEY).decrypt("not-base64"));
        assertConfigurationFailure(() -> new OAuthRevocationCipher(ENCRYPTION_KEY).decrypt("AQID"));
    }

    @Test
    void encrypt_invalidOrWrongLengthKey_failsAsConfigurationError() {
        assertConfigurationFailure(() -> new OAuthRevocationCipher("not-base64").encrypt("token"));
        assertConfigurationFailure(() -> new OAuthRevocationCipher(
                Base64.getEncoder().encodeToString(new byte[16])).encrypt("token"));
    }

    private void assertConfigurationFailure(org.assertj.core.api.ThrowableAssert.ThrowingCallable action) {
        assertThatThrownBy(action)
                .isInstanceOf(AuthenticationException.class)
                .extracting("errorCode")
                .isEqualTo(BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID);
    }
}
