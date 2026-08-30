package com.founder.userservice.exception.error.club;

import com.founder.userservice.exception.error.UserException;
import com.founder.userservice.exception.handler.BusinessErrorCodes;

public class ClubMembershipConflictException extends UserException {

    public ClubMembershipConflictException(String message) {
        super(BusinessErrorCodes.CLUB_MEMBERSHIP_CONFLICT, message);
    }
}
