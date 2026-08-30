package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class PasswordMismatchException extends UserException {
    public PasswordMismatchException(String message) {
        super(BusinessErrorCodes.PASSWORD_MISMATCH, message);
    }
}
