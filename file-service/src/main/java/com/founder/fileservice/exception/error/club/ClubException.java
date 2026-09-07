package com.founder.fileservice.exception.error.club;

import com.founder.fileservice.exception.error.file.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class ClubException extends FileException {

    public ClubException(BusinessErrorCodes errorCode) {
        super(errorCode);
    }
}
