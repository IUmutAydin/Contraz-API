package com.founder.debateapp.exception.error.argument;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ArgumentException extends DebateException {

    public ArgumentException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
