package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class RefreshTokenException extends UserException {
    public RefreshTokenException(String message) {
        super(BusinessErrorCodes.REFRESH_TOKEN_INVALID, message);
    }
}
