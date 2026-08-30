package com.founder.userservice.exception.error.club;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ClubAccessDeniedException extends UserException {

    public ClubAccessDeniedException(String message) {
        super(BusinessErrorCodes.CLUB_ACCESS_DENIED, message);
    }
}
