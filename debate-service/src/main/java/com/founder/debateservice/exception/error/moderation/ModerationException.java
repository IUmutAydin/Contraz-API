package com.founder.debateservice.exception.error.moderation;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class ModerationException extends BaseException {

    public ModerationException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public ModerationException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
