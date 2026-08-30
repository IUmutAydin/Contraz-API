package com.founder.debateapp.exception.error.reaction;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class DuplicateReactionException extends DebateException {

    public DuplicateReactionException() {
        super(BusinessErrorCodes.DUPLICATE_REACTION);
    }
}
