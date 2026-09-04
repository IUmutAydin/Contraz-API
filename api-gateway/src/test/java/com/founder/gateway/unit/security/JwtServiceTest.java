package com.founder.gateway.unit.security;

import com.founder.gateway.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final byte[] SECRET_BYTES =
            "gateway-jwt-test-secret-key-32bytes".getBytes(StandardCharsets.UTF_8);
    private static final byte[] OTHER_SECRET_BYTES =
            "gateway-jwt-other-secret-key-32bytes".getBytes(StandardCharsets.UTF_8);
    private static final SecretKey SIGNING_KEY = Keys.hmacShaKeyFor(SECRET_BYTES);
    private static final SecretKey OTHER_SIGNING_KEY = Keys.hmacShaKeyFor(OTHER_SECRET_BYTES);

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(Base64.getEncoder().encodeToString(SECRET_BYTES));
    }

    @Test
    void extractUsername_validSignedToken_returnsSubject() {
        String token = createToken(SIGNING_KEY, Instant.now().plusSeconds(60));

        assertThat(jwtService.extractUsername(token)).isEqualTo("user@example.com");
    }

    @Test
    void isTokenValid_validSignedToken_returnsTrue() {
        String token = createToken(SIGNING_KEY, Instant.now().plusSeconds(60));

        assertThat(jwtService.isTokenValid(token)).isTrue();
    }

    @Test
    void isTokenValid_expiredSignedToken_returnsFalse() {
        String token = createToken(SIGNING_KEY, Instant.now().minusSeconds(60));

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    @Test
    void isTokenValid_malformedToken_returnsFalse() {
        assertThat(jwtService.isTokenValid("not-a-jwt")).isFalse();
    }

    @Test
    void isTokenValid_tokenSignedWithDifferentKey_returnsFalse() {
        String token = createToken(OTHER_SIGNING_KEY, Instant.now().plusSeconds(60));

        assertThat(jwtService.isTokenValid(token)).isFalse();
    }

    private String createToken(SecretKey signingKey, Instant expiration) {
        return Jwts.builder()
                .subject("user@example.com")
                .issuedAt(new Date())
                .expiration(Date.from(expiration))
                .signWith(signingKey)
                .compact();
    }
}
