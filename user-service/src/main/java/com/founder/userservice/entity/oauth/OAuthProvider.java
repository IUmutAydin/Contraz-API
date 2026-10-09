package com.founder.userservice.entity.oauth;

import lombok.Getter;

import java.util.Set;

@Getter
public enum OAuthProvider {
    GOOGLE("https://www.googleapis.com/oauth2/v3/certs", Set.of("accounts.google.com", "https://accounts.google.com")),
    APPLE("https://appleid.apple.com/auth/keys", Set.of("https://appleid.apple.com"));

    private final String jwksUri;
    private final Set<String> acceptedIssuers;

    OAuthProvider(String jwksUri, Set<String> acceptedIssuers) {
        this.jwksUri = jwksUri;
        this.acceptedIssuers = acceptedIssuers;
    }
}
