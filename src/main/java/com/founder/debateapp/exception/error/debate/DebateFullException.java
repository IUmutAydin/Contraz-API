package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DebateFullException extends DebateException {

    public DebateFullException() {
        super(BusinessErrorCodes.DEBATE_FULL);
    }

    public DebateFullException(String message) {
        super(BusinessErrorCodes.DEBATE_FULL, message);
    }
}
