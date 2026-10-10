package com.founder.userservice.exception.error.legal;

import com.founder.userservice.exception.error.BaseException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class LegalException extends BaseException {

    public LegalException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
