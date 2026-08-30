package com.founder.debateapp.exception.error.club;

import com.founder.debateapp.exception.error.debate.DebateException;
import com.founder.debateapp.exception.handler.BusinessErrorCodes;

public class InvalidClubScopeException extends DebateException {

    public InvalidClubScopeException(String message) {
        super(BusinessErrorCodes.INVALID_CLUB_SCOPE, message);
    }
}
