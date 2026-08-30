package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class AccountAlreadyActivatedException extends UserException {
    public AccountAlreadyActivatedException(String message) {
        super(BusinessErrorCodes.ACCOUNT_ALREADY_ACTIVATED, message);
    }
}
