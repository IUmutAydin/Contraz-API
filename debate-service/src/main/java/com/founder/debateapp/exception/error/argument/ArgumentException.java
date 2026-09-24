package com.founder.debateapp.exception.error.argument;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ArgumentException extends BaseException {

    public ArgumentException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
