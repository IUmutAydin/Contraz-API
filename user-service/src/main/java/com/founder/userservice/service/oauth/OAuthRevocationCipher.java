package com.founder.userservice.service.oauth;

import com.founder.userservice.exception.error.authentication.AuthenticationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.security.SecureRandom;
import java.util.Base64;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_CONFIGURATION_INVALID;

@Component
public class OAuthRevocationCipher {

    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;

    private final String encryptionKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public OAuthRevocationCipher(@Value("${app.oauth.revocation.encryption-key:}") String encryptionKey) {
        this.encryptionKey = encryptionKey;
    }

    public String encrypt(String plaintext) {
        try {
            var iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_LENGTH, iv));
            var encrypted = cipher.doFinal(plaintext.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            var combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception exception) {
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID, exception);
        }
    }

    public String decrypt(String ciphertext) {
        try {
            var combined = Base64.getDecoder().decode(ciphertext);
            if (combined.length <= IV_LENGTH) {
                throw new IllegalArgumentException("Ciphertext is invalid");
            }
            var iv = java.util.Arrays.copyOfRange(combined, 0, IV_LENGTH);
            var encrypted = java.util.Arrays.copyOfRange(combined, IV_LENGTH, combined.length);
            var cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_LENGTH, iv));
            return new String(cipher.doFinal(encrypted), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID, exception);
        }
    }

    private SecretKey key() {
        try {
            var decoded = Base64.getDecoder().decode(encryptionKey);
            if (decoded.length != 32) {
                throw new IllegalArgumentException("Encryption key length is invalid");
            }
            return new SecretKeySpec(decoded, "AES");
        } catch (IllegalArgumentException exception) {
            throw new AuthenticationException(OAUTH_PROVIDER_CONFIGURATION_INVALID, exception);
        }
    }
}
