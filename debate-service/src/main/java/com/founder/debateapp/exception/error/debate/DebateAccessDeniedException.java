package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DebateAccessDeniedException extends DebateException {

    public DebateAccessDeniedException() {
        super(BusinessErrorCodes.DEBATE_ACCESS_DENIED);
    }

    public DebateAccessDeniedException(String message) {
        super(BusinessErrorCodes.DEBATE_ACCESS_DENIED, message);
    }
}
