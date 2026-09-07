package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ParticipantException extends DebateException {

    public ParticipantException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
