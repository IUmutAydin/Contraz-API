package com.founder.debateapp.exception.error.argument;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ArgumentNotFoundException extends DebateException {

    public ArgumentNotFoundException() {
        super(BusinessErrorCodes.ARGUMENT_NOT_FOUND);
    }
}
