package com.founder.debateapp.exception.error.reaction;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ReactionNotFoundException extends DebateException {

    public ReactionNotFoundException() {
        super(BusinessErrorCodes.REACTION_NOT_FOUND);
    }
}
