package com.founder.userservice.exception.error;

import com.founder.userservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class UserException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public UserException(BusinessErrorCodes errorCode) {
        super(errorCode.getDescription());
        this.errorCode = errorCode;
    }

    public UserException(BusinessErrorCodes errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public UserException(BusinessErrorCodes errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
