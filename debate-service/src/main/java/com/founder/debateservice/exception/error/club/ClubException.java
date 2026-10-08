package com.founder.debateservice.exception.error.club;

import com.founder.debateservice.exception.error.BaseException;
import com.founder.debateservice.exception.handler.BusinessErrorCodes;

public class ClubException extends BaseException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
