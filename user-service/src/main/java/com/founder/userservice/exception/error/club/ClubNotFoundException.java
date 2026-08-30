package com.founder.userservice.exception.error.club;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ClubNotFoundException extends UserException {

    public ClubNotFoundException(String message) {
        super(BusinessErrorCodes.CLUB_NOT_FOUND, message);
    }
}
