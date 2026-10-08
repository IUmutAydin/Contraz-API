package com.founder.debateservice.exception.error.chat;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class ChatException extends BaseException {

    public ChatException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
