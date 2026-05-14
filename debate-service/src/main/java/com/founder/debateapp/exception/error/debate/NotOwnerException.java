package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class NotOwnerException extends DebateException {

    public NotOwnerException() {
        super(BusinessErrorCodes.NOT_OWNER);
    }
}
