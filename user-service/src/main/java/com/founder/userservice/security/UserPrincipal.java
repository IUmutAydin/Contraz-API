package com.founder.userservice.security;

import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;

public record UserPrincipal(
        Integer id,
        String email,
        Collection<? extends GrantedAuthority> authorities
) {
    public static UserPrincipal of(Integer id, String email, Collection<? extends GrantedAuthority> authorities) {
        return new UserPrincipal(id, email, authorities);
    }
}
