package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VotingNotOpenException extends DebateException {

    public VotingNotOpenException() {
        super(BusinessErrorCodes.VOTING_NOT_OPEN);
    }
}
