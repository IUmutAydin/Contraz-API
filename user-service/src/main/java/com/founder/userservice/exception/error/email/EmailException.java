package com.founder.userservice.exception.error.email;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class EmailException extends BaseException {

    public EmailException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
