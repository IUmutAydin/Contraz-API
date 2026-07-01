package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class DebateException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public DebateException(BusinessErrorCodes errorCode) {
        super(errorCode.getDescription());
        this.errorCode = errorCode;
    }

    public DebateException(BusinessErrorCodes errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public DebateException(BusinessErrorCodes errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
