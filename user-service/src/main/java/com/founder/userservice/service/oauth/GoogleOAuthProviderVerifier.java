package com.founder.userservice.service.oauth;

import com.founder.userservice.config.OAuthProviderProperties;
import com.founder.userservice.entity.oauth.OAuthProvider;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GoogleOAuthProviderVerifier implements OAuthProviderVerifier {

    private final JwksTokenVerifier tokenVerifier;
    private final OAuthProviderProperties properties;

    @Override
    public OAuthProvider provider() {
        return OAuthProvider.GOOGLE;
    }

    @Override
    public VerifiedOAuthIdentity verify(OAuthTokenCredential credential) {
        var claims = tokenVerifier.verify(provider(), credential.identityToken(), credential.rawNonce(),
                properties.getGoogle().getAudiences());
        return toVerifiedIdentity(claims);
    }

    @Override
    public VerifiedOAuthIdentity verifyExchangedToken(OAuthTokenCredential credential) {
        var claims = tokenVerifier.verifyExchangedToken(provider(), credential.identityToken(),
                properties.getGoogle().getAudiences());
        return toVerifiedIdentity(claims);
    }

    private VerifiedOAuthIdentity toVerifiedIdentity(Claims claims) {
        var email = claims.get("email", String.class);
        Object emailVerifiedClaim = claims.get("email_verified");
        var emailVerified = emailVerifiedClaim instanceof Boolean verified
                ? verified
                : "true".equalsIgnoreCase(String.valueOf(emailVerifiedClaim));
        return new VerifiedOAuthIdentity(provider(), claims.getSubject(), email, emailVerified);
    }
}
