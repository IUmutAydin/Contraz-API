package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ParticipantNotKickedException extends DebateException {

    public ParticipantNotKickedException() {
        super(BusinessErrorCodes.PARTICIPANT_NOT_KICKED);
    }

    public ParticipantNotKickedException(String message) {
        super(BusinessErrorCodes.PARTICIPANT_NOT_KICKED, message);
    }
}
