package com.founder.notificationservice.security;

import org.springframework.security.core.GrantedAuthority;

import java.security.Principal;
import java.util.Collection;

public record UserPrincipal(
        Integer id,
        Collection<? extends GrantedAuthority> authorities
) implements Principal {

    public static UserPrincipal of(Integer id, Collection<? extends GrantedAuthority> authorities) {
        return new UserPrincipal(id, authorities);
    }

    @Override
    public String getName() {
        return String.valueOf(id);
    }
}
