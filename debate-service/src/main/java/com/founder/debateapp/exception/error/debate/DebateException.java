package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DebateException extends BaseException {

    public DebateException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public DebateException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
