package com.founder.fileservice.exception.error.club;

import com.founder.fileservice.exception.error.BaseException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class ClubException extends BaseException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
