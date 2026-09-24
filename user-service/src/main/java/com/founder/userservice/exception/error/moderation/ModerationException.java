package com.founder.userservice.exception.error.moderation;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ModerationException extends BaseException {

    public ModerationException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }

    public ModerationException(BusinessErrorCodes errorCode, Throwable cause) {
        super(errorCode, cause);
    }
}
