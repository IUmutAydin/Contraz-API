package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DuplicateReactionException extends DebateException {

    public DuplicateReactionException() {
        super(BusinessErrorCodes.DUPLICATE_REACTION);
    }
}
