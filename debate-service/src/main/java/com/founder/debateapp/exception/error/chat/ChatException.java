package com.founder.debateapp.exception.error.chat;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ChatException extends BaseException {

    public ChatException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
