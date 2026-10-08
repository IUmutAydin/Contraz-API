package com.founder.debateservice.unit.security;

import com.founder.debateservice.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UserPrincipalTest {

    @Test
    void getName_numericUserId_shouldReturnNumericIdForAuthenticationToken() {
        UserPrincipal principal = UserPrincipal.of(42, "user@example.com", List.of(new SimpleGrantedAuthority("ROLE_USER")));
        var authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.authorities());

        assertThat(principal.getName()).isEqualTo("42");
        assertThat(authentication.getName()).isEqualTo("42");
    }
}
