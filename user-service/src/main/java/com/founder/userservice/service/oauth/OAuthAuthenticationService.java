package com.founder.userservice.service.oauth;

import com.founder.userservice.dto.request.authentication.OAuthOnboardingRequest;
import com.founder.userservice.dto.request.authentication.OAuthSignInRequest;
import com.founder.userservice.dto.response.authentication.AuthenticationResponse;
import com.founder.userservice.entity.oauth.OAuthProvider;
import com.founder.userservice.exception.error.authentication.AuthenticationException;
import com.founder.userservice.mapper.oauth.OAuthCredentialMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.PROVIDER_TOKEN_INVALID;

@Service
@RequiredArgsConstructor
public class OAuthAuthenticationService {

    private final List<OAuthProviderVerifier> providerVerifiers;
    private final OAuthCredentialMapper credentialMapper;
    private final OAuthAccountService accountService;

    public AuthenticationResponse signIn(OAuthSignInRequest request) {
        var credential = credentialMapper.toCredential(request);
        return accountService.authenticate(verify(credential));
    }

    public AuthenticationResponse completeOnboarding(OAuthOnboardingRequest request) {
        var credential = credentialMapper.toCredential(request);
        return accountService.completeOnboarding(verify(credential), request);
    }

    public VerifiedOAuthIdentity verify(OAuthTokenCredential credential) {
        return verify(credential, false);
    }

    public VerifiedOAuthIdentity verifyExchangedToken(OAuthTokenCredential credential) {
        return verify(credential, true);
    }

    private VerifiedOAuthIdentity verify(OAuthTokenCredential credential, boolean exchangedToken) {
        OAuthProvider provider = credential.provider();
        OAuthProviderVerifier verifier = providerVerifiers.stream()
                .filter(candidate -> candidate.provider() == provider)
                .findFirst()
                .orElseThrow(() -> new AuthenticationException(PROVIDER_TOKEN_INVALID));
        var identity = exchangedToken
                ? verifier.verifyExchangedToken(credential)
                : verifier.verify(credential);
        if (identity.provider() != provider) {
            throw new AuthenticationException(PROVIDER_TOKEN_INVALID);
        }
        return identity;
    }
}
