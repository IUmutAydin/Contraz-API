package com.founder.userservice.exception.error.social;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class SocialException extends BaseException {

    public SocialException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
