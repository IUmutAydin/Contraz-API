package com.founder.userservice.exception.error.club;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ClubMembershipNotFoundException extends UserException {

    public ClubMembershipNotFoundException(String message) {
        super(BusinessErrorCodes.CLUB_MEMBERSHIP_NOT_FOUND, message);
    }
}
