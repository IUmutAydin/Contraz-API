package com.founder.debateapp.exception.error.moderation;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ModerationException extends BaseException {

    public ModerationException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public ModerationException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
