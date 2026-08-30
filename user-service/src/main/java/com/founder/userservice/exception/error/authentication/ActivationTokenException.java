package com.founder.userservice.exception.error.authentication;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ActivationTokenException extends UserException {
    public ActivationTokenException(String message) {
        super(BusinessErrorCodes.ACTIVATION_TOKEN_INVALID, message);
    }
}
