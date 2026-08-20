package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class KickedParticipantException extends DebateException {

    public KickedParticipantException() {
        super(BusinessErrorCodes.KICKED_PARTICIPANT);
    }

    public KickedParticipantException(String message) {
        super(BusinessErrorCodes.KICKED_PARTICIPANT, message);
    }
}
