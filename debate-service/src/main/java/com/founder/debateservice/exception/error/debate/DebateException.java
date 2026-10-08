package com.founder.debateservice.exception.error.debate;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class DebateException extends BaseException {

    public DebateException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public DebateException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
