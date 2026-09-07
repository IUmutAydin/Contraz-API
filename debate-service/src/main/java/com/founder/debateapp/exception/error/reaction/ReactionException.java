package com.founder.debateapp.exception.error.reaction;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ReactionException extends DebateException {

    public ReactionException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
