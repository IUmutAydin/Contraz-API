package com.founder.notificationservice.security;

import org.springframework.security.core.GrantedAuthority;

import java.security.Principal;
import java.util.Collection;

public record UserPrincipal(
        Integer id,
        String email,
        Collection<? extends GrantedAuthority> authorities
) implements Principal {

    public static UserPrincipal of(Integer id, String email, Collection<? extends GrantedAuthority> authorities) {
        return new UserPrincipal(id, email, authorities);
    }

    @Override
    public String getName() {
        return String.valueOf(id);
    }
}
