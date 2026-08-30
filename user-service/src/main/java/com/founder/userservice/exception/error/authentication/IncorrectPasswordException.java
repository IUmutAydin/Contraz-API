package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class IncorrectPasswordException extends UserException {
    public IncorrectPasswordException(String message) {
        super(BusinessErrorCodes.INCORRECT_PASSWORD, message);
    }
}
