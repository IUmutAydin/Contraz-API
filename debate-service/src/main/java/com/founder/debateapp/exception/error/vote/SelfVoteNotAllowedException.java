package com.founder.debateapp.exception.error.vote;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class SelfVoteNotAllowedException extends DebateException {

    public SelfVoteNotAllowedException() {
        super(BusinessErrorCodes.SELF_VOTE_NOT_ALLOWED);
    }
}
