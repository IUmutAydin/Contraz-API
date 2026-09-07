package com.founder.debateapp.exception.error.tag;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class TagException extends DebateException {

    public TagException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
