package com.founder.fileservice.exception.error.club;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class ClubAccessDeniedException extends FileException {

    public ClubAccessDeniedException(String message) {
        super(BusinessErrorCodes.CLUB_ACCESS_DENIED, message);
    }
}
