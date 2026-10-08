package com.founder.debateservice.exception.error.argument;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class ArgumentException extends BaseException {

    public ArgumentException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
