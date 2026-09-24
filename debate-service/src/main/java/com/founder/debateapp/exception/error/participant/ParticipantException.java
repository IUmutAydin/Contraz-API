package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ParticipantException extends BaseException {

    public ParticipantException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
