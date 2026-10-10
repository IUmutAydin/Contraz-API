package com.founder.userservice.controller.legal;

import com.founder.userservice.dto.response.legal.LegalDocumentResponse;
import com.founder.userservice.service.legal.LegalDocumentCatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Legal Documents")
@RestController
@RequiredArgsConstructor
public class LegalDocumentController {

    private final LegalDocumentCatalogService documentCatalogService;

    @Operation(summary = "Get the current terms and community guidelines")
    @GetMapping("/auth/legal-documents/current")
    public ResponseEntity<List<LegalDocumentResponse>> getCurrentDocuments() {
        var documents = documentCatalogService.documentsForRegistration().stream()
                .map(document -> new LegalDocumentResponse(
                        document.documentKey(),
                        document.version(),
                        document.url(),
                        document.locale(),
                        document.effectiveAt()))
                .toList();
        return ResponseEntity.ok(documents);
    }
}
