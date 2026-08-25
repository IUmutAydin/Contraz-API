package com.founder.debateapp.exception.error.debate;

import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class UserCannotBeInvitedException extends DebateException {

    public UserCannotBeInvitedException() {
        super(BusinessErrorCodes.USER_CANNOT_BE_INVITED);
    }
}
