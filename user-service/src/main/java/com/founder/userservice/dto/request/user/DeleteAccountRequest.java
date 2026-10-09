package com.founder.userservice.dto.request.user;

import jakarta.validation.constraints.Size;
import jakarta.validation.Valid;

public record DeleteAccountRequest(
        @Size(max = 16, message = "Password must be at most 16 characters")
        String password,
        @Valid
        OAuthDeletionProof oauthProof
) {
    public DeleteAccountRequest(String password) {
        this(password, null);
    }

    @Override
    public String toString() {
        return "DeleteAccountRequest[passwordPresent=" + (password != null && !password.isBlank())
                + ", oauthProofPresent=" + (oauthProof != null) + "]";
    }
}
