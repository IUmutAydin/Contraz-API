package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class InvalidDebateStatusException extends DebateException {

    public InvalidDebateStatusException() {
        super(BusinessErrorCodes.INVALID_DEBATE_STATUS);
    }

    public InvalidDebateStatusException(String message) {
        super(BusinessErrorCodes.INVALID_DEBATE_STATUS, message);
    }
}
