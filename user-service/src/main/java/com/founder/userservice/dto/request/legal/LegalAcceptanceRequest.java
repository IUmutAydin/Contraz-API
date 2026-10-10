package com.founder.userservice.dto.request.legal;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import java.util.List;

public record LegalAcceptanceRequest(
        @Schema(description = "Both current documents the user explicitly accepted")
        List<@Valid LegalDocumentAcceptanceRequest> documents
) {
}
