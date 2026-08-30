package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class NotParticipantException extends DebateException {

    public NotParticipantException() {
        super(BusinessErrorCodes.NOT_PARTICIPANT);
    }

    public NotParticipantException(String message) {
        super(BusinessErrorCodes.NOT_PARTICIPANT, message);
    }
}
