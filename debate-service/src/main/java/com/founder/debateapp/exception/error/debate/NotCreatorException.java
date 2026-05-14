package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class NotCreatorException extends DebateException {

    public NotCreatorException() {
        super(BusinessErrorCodes.NOT_CREATOR);
    }

    public NotCreatorException(String message) {
        super(BusinessErrorCodes.NOT_CREATOR, message);
    }
}
