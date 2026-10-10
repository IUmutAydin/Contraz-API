package com.founder.userservice.unit.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;
import io.jsonwebtoken.Jwts;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAKeyGenParameterSpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;

final class OAuthTestKeys {

    private OAuthTestKeys() {
    }

    static KeyPair generateRsaKeyPair() {
        try {
            var generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(new RSAKeyGenParameterSpec(2048, RSAKeyGenParameterSpec.F4));
            return generator.generateKeyPair();
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    static String signedIdentityToken(KeyPair keyPair,
                                      String keyId,
                                      OAuthProvider provider,
                                      List<String> audiences,
                                      String subject,
                                      Instant expiration,
                                      String nonce) {
        var builder = Jwts.builder()
                .issuer(provider.getAcceptedIssuers().iterator().next());
        if (subject != null) {
            builder.subject(subject);
        }
        if (audiences != null) {
            var audience = builder.audience();
            audiences.forEach(audience::add);
            audience.and();
        }
        if (expiration != null) {
            builder.expiration(Date.from(expiration));
        }
        if (nonce != null) {
            builder.claim("nonce", nonce);
        }
        return builder
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .header()
                .keyId(keyId)
                .and()
                .compact();
    }

    static Map<String, Object> rsaJwk(RSAPublicKey publicKey, String keyId) {
        return Map.of(
                "kty", "RSA",
                "kid", keyId,
                "alg", "RS256",
                "use", "sig",
                "n", base64Url(publicKey.getModulus()),
                "e", base64Url(publicKey.getPublicExponent()));
    }

    private static String base64Url(BigInteger value) {
        var bytes = value.toByteArray();
        if (bytes.length > 1 && bytes[0] == 0) {
            bytes = java.util.Arrays.copyOfRange(bytes, 1, bytes.length);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
