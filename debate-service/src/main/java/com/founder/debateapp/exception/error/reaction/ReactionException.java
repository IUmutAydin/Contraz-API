package com.founder.debateapp.exception.error.reaction;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ReactionException extends BaseException {

    public ReactionException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
