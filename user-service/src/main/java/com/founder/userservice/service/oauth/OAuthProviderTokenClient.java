package com.founder.userservice.service.oauth;

import com.founder.userservice.entity.oauth.OAuthProvider;

public interface OAuthProviderTokenClient {

    OAuthProvider provider();

    OAuthTokenExchangeResult exchangeAuthorizationCode(String authorizationCode);

    void revoke(String token, String tokenTypeHint);
}
