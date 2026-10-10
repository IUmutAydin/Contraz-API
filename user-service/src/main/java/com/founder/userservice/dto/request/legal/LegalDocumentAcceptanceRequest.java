package com.founder.userservice.dto.request.legal;

import com.founder.userservice.entity.legal.LegalDocumentKey;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LegalDocumentAcceptanceRequest(
        @Schema(description = "Accepted document key", example = "TERMS_OF_SERVICE")
        @NotNull LegalDocumentKey documentKey,
        @Schema(description = "Version shown to the user", example = "2026-10-10")
        @NotBlank @Size(max = 100) String version,
        @Schema(description = "Locale shown to the user", example = "tr-TR")
        @NotBlank @Size(max = 20) String locale
) {
}
