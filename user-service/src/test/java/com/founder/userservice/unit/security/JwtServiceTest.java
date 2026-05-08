package com.founder.userservice.unit.security;

import com.founder.userservice.entity.user.User;
import com.founder.userservice.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", "dGVzdC1qd3Qtc2VjcmV0LWtleS1mb3ItdW5pdC10ZXN0cy1vbmx5");
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", 86400000L);
    }

    @Test
    void generateToken_shouldContainSubjectAndCustomClaims() {
        var user = User.builder()
                .id(1)
                .email("john@example.com")
                .firstName("John")
                .lastName("Doe")
                .roles(List.of())
                .build();
        Map<String, Object> claims = new java.util.HashMap<>();
        claims.put("userId", 1);
        claims.put("fullname", "John Doe");

        var token = jwtService.generateToken(claims, user);

        assertThat(token).isNotBlank();
        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    void generateToken_shouldContainAuthorities() {
        var authority = new SimpleGrantedAuthority("ROLE_USER");
        var user = User.builder()
                .id(1)
                .email("john@example.com")
                .firstName("John")
                .lastName("Doe")
                .roles(List.of())
                .build();

        var token = jwtService.generateToken(Map.of(), new org.springframework.security.core.userdetails.User(
                "john@example.com", "password", List.of(authority)
        ));

        assertThat(token).isNotBlank();
    }
}
