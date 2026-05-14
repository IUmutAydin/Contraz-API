package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class AlreadyParticipantException extends DebateException {

    public AlreadyParticipantException() {
        super(BusinessErrorCodes.JOIN_REQUEST_ALREADY_PENDING);
    }

    public AlreadyParticipantException(String message) {
        super(BusinessErrorCodes.JOIN_REQUEST_ALREADY_PENDING, message);
    }
}
