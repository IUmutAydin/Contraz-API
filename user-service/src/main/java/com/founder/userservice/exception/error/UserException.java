package com.founder.userservice.exception.error;

import com.founder.userservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class UserException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public UserException(BusinessErrorCodes errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public UserException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
