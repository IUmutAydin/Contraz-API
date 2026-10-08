package com.founder.debateservice.exception.error.vote;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class VoteException extends BaseException {

    public VoteException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
