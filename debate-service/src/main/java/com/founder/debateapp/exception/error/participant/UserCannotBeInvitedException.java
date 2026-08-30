package com.founder.debateapp.exception.error.participant;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class UserCannotBeInvitedException extends DebateException {

    public UserCannotBeInvitedException() {
        super(BusinessErrorCodes.USER_CANNOT_BE_INVITED);
    }
}
