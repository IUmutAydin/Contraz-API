package com.founder.userservice.dto.request.authentication;

import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import com.founder.userservice.entity.oauth.OAuthProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record OAuthOnboardingRequest(
        @Schema(description = "Identity provider", example = "GOOGLE")
        @NotNull OAuthProvider provider,
        @Schema(description = "Provider identity token; never store or log this value", maxLength = 16384)
        @NotBlank @Size(max = 16384) String identityToken,
        @Schema(description = "Raw nonce used for the provider authorization request", maxLength = 256)
        @NotBlank @Size(min = 16, max = 256) String rawNonce,
        @Schema(description = "Apple authorization code used by the Apple token exchange")
        @Size(max = 8192) String authorizationCode,
        @Schema(description = "User's first name", example = "John", minLength = 2, maxLength = 50)
        @NotBlank @Size(min = 2, max = 50) String firstName,
        @Schema(description = "User's last name", example = "Doe", minLength = 2, maxLength = 50)
        @NotBlank @Size(min = 2, max = 50) String lastName,
        @Schema(description = "Unique username — letters, numbers, and underscores only", example = "john_doe42", minLength = 3, maxLength = 30)
        @NotBlank @Size(min = 3, max = 30)
        @Pattern(regexp = "^[a-zA-Z0-9_]+$") String userName,
        @Schema(description = "Date of birth — must be a past date", example = "1995-06-15")
        @NotNull @Past LocalDate birthDate,
        @Schema(description = "Current Terms of Service and Community Guidelines accepted by the user")
        @Valid LegalAcceptanceRequest legalAcceptance
) {
    public OAuthOnboardingRequest(
            OAuthProvider provider,
            String identityToken,
            String rawNonce,
            String authorizationCode,
            String firstName,
            String lastName,
            String userName,
            LocalDate birthDate) {
        this(provider, identityToken, rawNonce, authorizationCode,
                firstName, lastName, userName, birthDate, null);
    }

    @Override
    public String toString() {
        return "OAuthOnboardingRequest[provider=" + provider + "]";
    }
}
