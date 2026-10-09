package com.founder.userservice.dto.request.user;

import com.founder.userservice.entity.oauth.OAuthProvider;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OAuthDeletionProof(
        @NotNull OAuthProvider provider,
        @NotBlank @Size(max = 16384) String identityToken,
        @NotBlank @Size(min = 16, max = 256) String rawNonce,
        @NotBlank @Size(max = 8192) String authorizationCode
) {
    @Override
    public String toString() {
        return "OAuthDeletionProof[provider=" + provider + "]";
    }
}
