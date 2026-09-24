package com.founder.debateapp.exception.error.tag;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class TagException extends BaseException {

    public TagException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
