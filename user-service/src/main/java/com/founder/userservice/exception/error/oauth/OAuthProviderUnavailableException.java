package com.founder.userservice.exception.error.oauth;

import com.founder.userservice.exception.error.BaseException;

import static com.founder.userservice.exception.handler.BusinessErrorCodes.OAUTH_PROVIDER_UNAVAILABLE;

public class OAuthProviderUnavailableException extends BaseException {

    public OAuthProviderUnavailableException(Throwable cause) {
        super(OAUTH_PROVIDER_UNAVAILABLE, cause);
    }
}
