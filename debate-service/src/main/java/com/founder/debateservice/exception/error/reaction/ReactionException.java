package com.founder.debateservice.exception.error.reaction;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class ReactionException extends BaseException {

    public ReactionException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
