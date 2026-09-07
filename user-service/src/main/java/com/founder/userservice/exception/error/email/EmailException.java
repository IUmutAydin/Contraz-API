package com.founder.userservice.exception.error.email;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class EmailException extends UserException {

    public EmailException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
