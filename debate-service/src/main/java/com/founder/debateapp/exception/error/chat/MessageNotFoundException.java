package com.founder.debateapp.exception.error.chat;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class MessageNotFoundException extends DebateException {

    public MessageNotFoundException() {
        super(BusinessErrorCodes.MESSAGE_NOT_FOUND);
    }
}
