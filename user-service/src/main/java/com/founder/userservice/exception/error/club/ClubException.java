package com.founder.userservice.exception.error.club;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ClubException extends BaseException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
