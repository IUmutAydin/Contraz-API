package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DebateNotLiveException extends DebateException {

    public DebateNotLiveException() {
        super(BusinessErrorCodes.DEBATE_NOT_LIVE);
    }
}
