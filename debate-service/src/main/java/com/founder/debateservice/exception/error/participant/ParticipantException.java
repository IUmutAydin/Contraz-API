package com.founder.debateservice.exception.error.participant;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class ParticipantException extends BaseException {

    public ParticipantException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
