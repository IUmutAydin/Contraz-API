package com.founder.userservice.controller.oauth;

import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.request.authentication.OAuthSignInRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.exception.handler.ExceptionResponse;
import com.founder.userservice.service.oauth.OAuthAuthenticationService;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "OAuth Authentication")
@RestController
@RequestMapping("/auth/oauth")
@RequiredArgsConstructor
public class OAuthAuthenticationController {

    private final OAuthAuthenticationService oauthAuthenticationService;

    @Operation(summary = "Sign in with a verified Google or Apple identity")
    @PostMapping("/sign-in")
    public ResponseEntity<AuthenticationResponse> signIn(@Valid @RequestBody OAuthSignInRequest request) {
        return ResponseEntity.ok(oauthAuthenticationService.signIn(request));
    }

    @Operation(summary = "Complete the profile for a new Google or Apple identity")
    @PostMapping("/onboarding")
    public ResponseEntity<AuthenticationResponse> completeOnboarding(
            @Valid @RequestBody OAuthOnboardingRequest request) {
        return ResponseEntity.ok(oauthAuthenticationService.completeOnboarding(request));
    }
}
