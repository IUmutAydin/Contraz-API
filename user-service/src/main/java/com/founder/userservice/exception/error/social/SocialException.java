package com.founder.userservice.exception.error.social;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class SocialException extends UserException {

    public SocialException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
