package com.founder.userservice.controller.legal;

import com.founder.userservice.dto.request.legal.LegalAcceptanceRequest;
import com.founder.userservice.dto.response.legal.LegalAcceptanceStatusResponse;
import com.founder.userservice.security.UserPrincipal;
import com.founder.userservice.service.legal.LegalAcceptanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Legal Acceptance")
@RestController
@RequiredArgsConstructor
public class LegalAcceptanceController {

    private final LegalAcceptanceService legalAcceptanceService;

    @Operation(summary = "Get the current user's acceptance status")
    @GetMapping("/user/me/legal-acceptances")
    public ResponseEntity<List<LegalAcceptanceStatusResponse>> getCurrentStatus(
            @AuthenticationPrincipal UserPrincipal currentUser) {
        return ResponseEntity.ok(legalAcceptanceService.getCurrentStatus(currentUser.id()));
    }

    @Operation(summary = "Accept the current terms and community guidelines")
    @PostMapping("/user/me/legal-acceptances")
    public ResponseEntity<Void> acceptCurrentDocuments(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody LegalAcceptanceRequest request) {
        legalAcceptanceService.acceptCurrentDocuments(currentUser.id(), request);
        return ResponseEntity.noContent().build();
    }
}
