package com.founder.debateapp.exception.error.vote;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VotingTypeConflictException extends DebateException {

    public VotingTypeConflictException() {
        super(BusinessErrorCodes.VOTING_TYPE_CONFLICT);
    }
}
