package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;
import lombok.Getter;

@Getter
public class DebateException extends RuntimeException {

    private final BusinessErrorCodes errorCode;

    public DebateException(BusinessErrorCodes errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }

    public DebateException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }
}
