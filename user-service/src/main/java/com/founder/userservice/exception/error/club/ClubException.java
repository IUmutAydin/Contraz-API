package com.founder.userservice.exception.error.club;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ClubException extends UserException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
