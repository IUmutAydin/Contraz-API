package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ParticipantNotKickedException extends DebateException {

    public ParticipantNotKickedException() {
        super(BusinessErrorCodes.PARTICIPANT_NOT_KICKED);
    }

    public ParticipantNotKickedException(String message) {
        super(BusinessErrorCodes.PARTICIPANT_NOT_KICKED, message);
    }
}
