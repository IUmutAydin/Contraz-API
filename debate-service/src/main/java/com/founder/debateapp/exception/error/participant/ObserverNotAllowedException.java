package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ObserverNotAllowedException extends DebateException {

    public ObserverNotAllowedException() {
        super(BusinessErrorCodes.OBSERVER_NOT_ALLOWED);
    }
}
