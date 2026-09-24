package com.founder.debateapp.exception.error.vote;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class VoteException extends BaseException {

    public VoteException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
