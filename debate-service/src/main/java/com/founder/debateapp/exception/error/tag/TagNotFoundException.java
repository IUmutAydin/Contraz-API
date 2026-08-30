package com.founder.debateapp.exception.error.tag;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class TagNotFoundException extends DebateException {
    public TagNotFoundException() {
        super(BusinessErrorCodes.TAG_NOT_FOUND);
    }

    public TagNotFoundException(String message) {
        super(BusinessErrorCodes.TAG_NOT_FOUND, message);
    }
}
