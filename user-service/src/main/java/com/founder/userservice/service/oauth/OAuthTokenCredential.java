package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;

public record OAuthTokenCredential(
        OAuthProvider provider,
        String identityToken,
        String rawNonce,
        String authorizationCode
) {
    @Override
    public String toString() {
        return "OAuthTokenCredential[provider=" + provider + "]";
    }
}
