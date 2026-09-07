package com.founder.debateapp.exception.error.vote;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VoteException extends DebateException {

    public VoteException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
