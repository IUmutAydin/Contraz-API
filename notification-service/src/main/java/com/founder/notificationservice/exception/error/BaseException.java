package com.founder.notificationservice.exception.error;

import com.founder.notificationservice.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public abstract class BaseException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    protected BaseException(BusinessErrorCodes errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    protected BaseException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
