package com.founder.debateservice.exception.error.tag;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class TagException extends BaseException {

    public TagException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
