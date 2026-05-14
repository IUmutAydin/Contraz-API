package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ArgumentNotFoundException extends DebateException {

    public ArgumentNotFoundException() {
        super(BusinessErrorCodes.ARGUMENT_NOT_FOUND);
    }
}
