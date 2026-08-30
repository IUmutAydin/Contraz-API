package com.founder.debateapp.exception.error.vote;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VotingNotOpenException extends DebateException {

    public VotingNotOpenException() {
        super(BusinessErrorCodes.VOTING_NOT_OPEN);
    }
}
