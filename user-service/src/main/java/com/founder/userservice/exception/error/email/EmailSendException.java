package com.founder.userservice.exception.error.email;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class EmailSendException extends UserException {
    public EmailSendException(String message) {
        super(BusinessErrorCodes.EMAIL_SEND_FAILED, message);
    }
}
