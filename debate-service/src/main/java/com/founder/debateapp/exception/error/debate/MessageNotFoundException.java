package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class MessageNotFoundException extends DebateException {

    public MessageNotFoundException() {
        super(BusinessErrorCodes.MESSAGE_NOT_FOUND);
    }
}
