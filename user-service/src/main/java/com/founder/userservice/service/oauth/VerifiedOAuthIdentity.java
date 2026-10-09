package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;

public record VerifiedOAuthIdentity(
        OAuthProvider provider,
        String subject,
        String email,
        boolean emailVerified
) {
}
