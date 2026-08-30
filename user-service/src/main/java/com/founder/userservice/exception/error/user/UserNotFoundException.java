package com.founder.userservice.exception.error.user;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class UserNotFoundException extends UserException {
    public UserNotFoundException(String message) {
        super(BusinessErrorCodes.USER_NOT_FOUND, message);
    }
}
