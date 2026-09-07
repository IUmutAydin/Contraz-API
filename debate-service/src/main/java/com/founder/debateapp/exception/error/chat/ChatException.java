package com.founder.debateapp.exception.error.chat;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ChatException extends DebateException {

    public ChatException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
