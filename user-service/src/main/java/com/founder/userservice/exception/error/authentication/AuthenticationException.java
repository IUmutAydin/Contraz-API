package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class AuthenticationException extends BaseException {

    public AuthenticationException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
