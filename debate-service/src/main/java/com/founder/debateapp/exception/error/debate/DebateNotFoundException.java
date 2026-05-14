package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DebateNotFoundException extends DebateException {

    public DebateNotFoundException() {
        super(BusinessErrorCodes.DEBATE_NOT_FOUND);
    }

    public DebateNotFoundException(String message) {
        super(BusinessErrorCodes.DEBATE_NOT_FOUND, message);
    }
}
