package com.founder.debateapp.exception.error.club;

import com.founder.debateapp.exception.error.BaseException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class ClubException extends BaseException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
