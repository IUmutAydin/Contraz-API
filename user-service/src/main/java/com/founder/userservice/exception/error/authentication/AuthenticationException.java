package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class AuthenticationException extends UserException {

    public AuthenticationException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
