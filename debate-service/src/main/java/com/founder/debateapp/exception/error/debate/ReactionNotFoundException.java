package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ReactionNotFoundException extends DebateException {

    public ReactionNotFoundException() {
        super(BusinessErrorCodes.REACTION_NOT_FOUND);
    }
}
