package com.founder.userservice.exception.error.user;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class UserException extends BaseException {

    public UserException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public UserException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
