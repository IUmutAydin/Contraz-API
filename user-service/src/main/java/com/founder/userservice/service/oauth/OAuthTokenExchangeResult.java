package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;

public record OAuthTokenExchangeResult(
        OAuthProvider provider,
        String identityToken,
        String refreshToken,
        String accessToken
) {
    @Override
    public String toString() {
        return "OAuthTokenExchangeResult[provider=" + provider + ", tokens=redacted]";
    }
}
