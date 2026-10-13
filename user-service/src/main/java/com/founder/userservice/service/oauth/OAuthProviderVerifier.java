package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;

public interface OAuthProviderVerifier {

    OAuthProvider provider();

    VerifiedOAuthIdentity verify(OAuthTokenCredential credential);

    default VerifiedOAuthIdentity verifyExchangedToken(OAuthTokenCredential credential) {
        return verify(credential);
    }
}
