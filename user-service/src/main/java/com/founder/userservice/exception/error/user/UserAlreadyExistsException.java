package com.founder.userservice.exception.error.user;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class UserAlreadyExistsException extends UserException {
    public UserAlreadyExistsException(String message) {
        super(BusinessErrorCodes.USER_ALREADY_EXISTS, message);
    }
}
