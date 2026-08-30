package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class AlreadyParticipantException extends DebateException {

    public AlreadyParticipantException() {
        super(BusinessErrorCodes.JOIN_REQUEST_ALREADY_PENDING);
    }

    public AlreadyParticipantException(String message) {
        super(BusinessErrorCodes.JOIN_REQUEST_ALREADY_PENDING, message);
    }
}
