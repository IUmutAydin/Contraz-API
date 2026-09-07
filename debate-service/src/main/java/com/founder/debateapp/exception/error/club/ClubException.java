package com.founder.debateapp.exception.error.club;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ClubException extends DebateException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
